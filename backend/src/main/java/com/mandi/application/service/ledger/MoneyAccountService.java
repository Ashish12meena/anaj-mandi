package com.mandi.application.service.ledger;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.AddMoneyAccountUseCase;
import com.mandi.application.port.in.ListMoneyAccountsUseCase;
import com.mandi.application.port.in.dto.AddMoneyAccountCommand;
import com.mandi.application.port.in.dto.MoneyAccountListResult;
import com.mandi.application.port.in.dto.MoneyAccountResult;
import com.mandi.application.port.in.dto.MoneyAccountsQuery;
import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.ledger.LedgerAccount;
import com.mandi.domain.entity.ledger.MoneyAccount;
import com.mandi.domain.enums.AccountType;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.MoneyAccountType;
import com.mandi.domain.enums.Permission;
import com.mandi.domain.policy.FirmStarterSet;

/**
 * Cash and bank accounts (PRD 13.2). Every firm starts with "Cash"; adding more needs MONEY_ADD_ACCOUNT. Each account
 * has its own asset ledger account, numbered after Cash (1101, 1102, ...). Names are unique in the
 * firm, ignoring case.
 */
@Service
class MoneyAccountService implements ListMoneyAccountsUseCase, AddMoneyAccountUseCase {

    private static final String ENTITY = "money_account";
    private static final String MONEY_CODE_PREFIX = "11";
    private static final Pattern LAST4 = Pattern.compile("^[0-9]{4}$");
    private static final Pattern IFSC = Pattern.compile("^[A-Z]{4}0[A-Z0-9]{6}$");

    private final LedgerRepositoryPort ledger;
    private final FirmRepositoryPort firms;
    private final FirmAccess access;
    private final AuditRecorder audit;

    MoneyAccountService(LedgerRepositoryPort ledger, FirmRepositoryPort firms, FirmAccess access, AuditRecorder audit) {
        this.ledger = ledger;
        this.firms = firms;
        this.access = access;
        this.audit = audit;
    }

    @Override
    @Transactional(readOnly = true)
    public MoneyAccountListResult list(MoneyAccountsQuery query) {
        // Each action needs its permission.view sees what it holds.
        boolean showBalances = access.member(query.firmId(), query.actorUserId()).can(Permission.MONEY_VIEW);
        List<MoneyAccount> accounts = ledger.findMoneyAccounts(query.firmId());
        Map<Long, BigDecimal> balances = ledger.balances(query.firmId(),
                accounts.stream().map(MoneyAccount::getLedgerAccountId).toList());
        return new MoneyAccountListResult(accounts.stream()
                .sorted(Comparator.comparing((MoneyAccount m) -> m.getType() != MoneyAccountType.CASH))
                .map(m -> toResult(m, showBalances ? balances.getOrDefault(m.getLedgerAccountId(), BigDecimal.ZERO) : null))
                .toList());
    }

    @Override
    @Transactional
    public MoneyAccountResult add(AddMoneyAccountCommand command) {
        Long firmId = command.firmId();
        Long actor = command.actorUserId();
        access.require(firmId, actor, Permission.MONEY_ADD_ACCOUNT);
        // One at a time per firm: the name check and the next account code stay right.
        firms.lockFirm(firmId).orElseThrow(() -> ApiException.of(MandiErrorCode.FIRM_NOT_FOUND));

        String name = tidy(command.name());
        String bankName = tidy(command.bankName());
        String last4 = tidy(command.accountNoLast4());
        String ifsc = tidy(command.ifsc()) == null ? null : tidy(command.ifsc()).toUpperCase(Locale.ROOT);
        List<FieldViolation> errors = new ArrayList<>();
        if (name == null) {
            errors.add(new FieldViolation("name", FieldErrorCode.REQUIRED, "Enter the account name."));
        }
        if (command.type() == null) {
            errors.add(new FieldViolation("type", FieldErrorCode.REQUIRED, "Choose cash or bank."));
        }
        if (last4 != null && !LAST4.matcher(last4).matches()) {
            errors.add(new FieldViolation("accountNoLast4", FieldErrorCode.INVALID_FORMAT,
                    "Enter the last 4 digits of the account number."));
        }
        if (ifsc != null && !IFSC.matcher(ifsc).matches()) {
            errors.add(new FieldViolation("ifsc", FieldErrorCode.INVALID_FORMAT, "Enter a valid IFSC, e.g. SBIN0001234."));
        }
        if (!errors.isEmpty()) {
            throw ApiException.invalid(errors);
        }
        if (ledger.moneyAccountNameTaken(firmId, name)) {
            throw ApiException.of(MandiErrorCode.MONEY_ACCOUNT_NAME_TAKEN);
        }

        int next = ledger.findMaxCode(firmId, MONEY_CODE_PREFIX).map(Integer::parseInt)
                .orElse(Integer.parseInt(FirmStarterSet.CASH_LEDGER_CODE) - 1) + 1;
        LedgerAccount account = new LedgerAccount();
        account.setFirmId(firmId);
        account.setCode(String.valueOf(next));
        account.setNameEn(name);
        account.setAccountType(AccountType.ASSET);
        account.setSystem(false);
        account.setCreatedBy(actor);
        account = ledger.saveAccount(account);

        MoneyAccount money = new MoneyAccount();
        money.setFirmId(firmId);
        money.setName(name);
        money.setType(command.type());
        boolean bank = command.type() == MoneyAccountType.BANK;
        money.setBankName(bank ? bankName : null);
        money.setAccountNoLast4(bank ? last4 : null);
        money.setIfsc(bank ? ifsc : null);
        money.setLedgerAccountId(account.getId());
        money.setCreatedBy(actor);
        money = ledger.saveMoneyAccount(money);

        Map<String, Object> after = new LinkedHashMap<>();
        after.put("name", name);
        after.put("type", command.type().name());
        after.put("bankName", money.getBankName());
        after.put("accountNoLast4", money.getAccountNoLast4());
        after.put("ifsc", money.getIfsc());
        audit.record(firmId, actor, ENTITY, money.getId(), AuditAction.CREATE, null, after, null);
        return toResult(money, BigDecimal.ZERO);
    }

    static MoneyAccountResult toResult(MoneyAccount m, BigDecimal balance) {
        return new MoneyAccountResult(m.getPublicId(), m.getName(), m.getType(), m.getBankName(), m.getAccountNoLast4(),
                m.getIfsc(), m.isActive(), balance == null ? null : balance.setScale(2));
    }

    private static String tidy(String text) {
        if (text == null) {
            return null;
        }
        String t = text.strip().replaceAll("\s+", " ");
        return t.isEmpty() ? null : t;
    }
}
