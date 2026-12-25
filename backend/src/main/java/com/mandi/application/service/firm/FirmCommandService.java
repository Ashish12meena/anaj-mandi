package com.mandi.application.service.firm;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.CreateFirmUseCase;
import com.mandi.application.port.in.SwitchFirmUseCase;
import com.mandi.application.port.in.dto.ActiveFirmResult;
import com.mandi.application.port.in.dto.CreateFirmCommand;
import com.mandi.application.port.in.dto.FirmCreatedResult;
import com.mandi.application.port.in.dto.SwitchFirmCommand;
import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.application.port.out.GodownRepositoryPort;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.application.port.out.MandiRepositoryPort;
import com.mandi.application.port.out.UserFirmView;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.firm.Firm;
import com.mandi.domain.entity.firm.FirmRole;
import com.mandi.domain.entity.firm.Godown;
import com.mandi.domain.entity.identity.FirmMembership;
import com.mandi.domain.entity.ledger.ExpenseCategory;
import com.mandi.domain.entity.ledger.LedgerAccount;
import com.mandi.domain.entity.ledger.MoneyAccount;
import com.mandi.domain.entity.masters.Mandi;
import com.mandi.domain.enums.AccountType;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.MembershipStatus;
import com.mandi.domain.enums.MoneyAccountType;
import com.mandi.domain.policy.BusinessCalendar;
import com.mandi.domain.policy.FirmStarterSet;
import com.mandi.domain.policy.MobileNumber;
import com.mandi.domain.policy.StarterRoles;
import com.mandi.infrastructure.config.properties.AppProperties;

/**
 * Firm registration and switching (PRD 4.2-4.5).
 *
 * <p>Creating a firm is one transaction (db/migration/V1_02__firm.sql "New firm setup"): the firm, the
 * owner membership, the four starter roles, the system ledger accounts, the 10 expense
 * categories, the Cash account, "Main godown" and the firm's copy of the chosen mandi's standard
 * settings. Either all of it
 * exists or none of it does.
 */
@Service
class FirmCommandService implements CreateFirmUseCase, SwitchFirmUseCase {

    private final FirmRepositoryPort firms;
    private final GodownRepositoryPort godowns;
    private final LedgerRepositoryPort ledger;
    private final MandiRepositoryPort mandis;
    private final StandardSettingsCopy standardCopy;
    private final AuditRecorder audit;
    private final AppProperties properties;
    private final Clock clock;

    FirmCommandService(FirmRepositoryPort firms, GodownRepositoryPort godowns, LedgerRepositoryPort ledger,
                       MandiRepositoryPort mandis, StandardSettingsCopy standardCopy, AuditRecorder audit,
                       AppProperties properties, Clock clock) {
        this.firms = firms;
        this.godowns = godowns;
        this.ledger = ledger;
        this.mandis = mandis;
        this.standardCopy = standardCopy;
        this.audit = audit;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional
    public FirmCreatedResult create(CreateFirmCommand command) {
        String mobile = validate(command);
        Mandi mandi = command.mandiId() == null
                ? mandis.findAppDefault().orElseThrow(() -> ApiException.of(MandiErrorCode.NO_DEFAULT_MANDI))
                : mandis.findActiveByPublicId(command.mandiId()).orElseThrow(() -> ApiException.of(MandiErrorCode.MANDI_NOT_FOUND));

        Long actor = command.actorUserId();
        Instant now = clock.instant();
        LocalDate today = BusinessCalendar.today(now, properties.businessTimeZone());

        Firm firm = new Firm();
        firm.setName(command.name().strip());
        firm.setOwnerName(blankToNull(command.ownerName()));
        firm.setMobile(mobile);
        firm.setEmail(blankToNull(command.email()));
        firm.setAddress(blankToNull(command.address()));
        firm.setCity(blankToNull(command.city()));
        firm.setDistrict(blankToNull(command.district()));
        firm.setState(blankToNull(command.state()));
        firm.setPincode(blankToNull(command.pincode()));
        firm.setBusinessInfo(blankToNull(command.businessInfo()));
        firm.setGoLiveDate(today);
        firm.setSettingsChangedAt(now);
        firm.setCreatedBy(actor);
        firm = firms.saveFirm(firm);
        Long firmId = firm.getId();

        FirmMembership owner = new FirmMembership();
        owner.setFirmId(firmId);
        owner.setUserId(actor);
        owner.setRole(MembershipRole.OWNER);
        owner.setStatus(MembershipStatus.ACTIVE);
        owner.setLastActiveAt(now);
        owner.setCreatedBy(actor);
        firms.saveMembership(owner);

        for (StarterRoles.Role starter : StarterRoles.ALL) {
            FirmRole role = FirmRole.starter(firmId, starter.key(), starter.nameEn());
            role.setPermissions(starter.permissions());
            role.setCreatedBy(actor);
            firms.saveRole(role);
        }

        for (FirmStarterSet.Account account : FirmStarterSet.SYSTEM_ACCOUNTS) {
            saveAccount(firmId, actor, account.code(), account.nameEn(), account.type(), account.systemKey());
        }
        for (FirmStarterSet.Category seeded : FirmStarterSet.EXPENSE_CATEGORIES) {
            LedgerAccount account = saveAccount(firmId, actor, seeded.ledgerCode(), seeded.nameEn(), AccountType.EXPENSE, null);
            ExpenseCategory category = new ExpenseCategory();
            category.setFirmId(firmId);
            category.setNameEn(seeded.nameEn());
            category.setSystemKey(seeded.key());
            category.setLedgerAccountId(account.getId());
            category.setCreatedBy(actor);
            ledger.saveCategory(category);
        }

        LedgerAccount cashLedger = saveAccount(firmId, actor, FirmStarterSet.CASH_LEDGER_CODE,
                FirmStarterSet.CASH_ACCOUNT_NAME, AccountType.ASSET, null);
        MoneyAccount cash = new MoneyAccount();
        cash.setFirmId(firmId);
        cash.setName(FirmStarterSet.CASH_ACCOUNT_NAME);
        cash.setType(MoneyAccountType.CASH);
        cash.setLedgerAccountId(cashLedger.getId());
        cash.setCreatedBy(actor);
        ledger.saveMoneyAccount(cash);

        Godown godown = new Godown();
        godown.setFirmId(firmId);
        godown.setName(FirmStarterSet.MAIN_GODOWN_NAME);
        godown.setDefault(true);
        godown.setCreatedBy(actor);
        godowns.save(godown);

        standardCopy.addMandi(firmId, actor, mandi, today, true);

        Map<String, Object> after = new LinkedHashMap<>();
        after.put("name", firm.getName());
        after.put("mobile", firm.getMobile());
        after.put("mandi", mandi.getNameEn());
        after.put("goLiveDate", today.toString());
        audit.record(firmId, actor, "firm", firmId, AuditAction.CREATE, null, after, null);

        return new FirmCreatedResult(firmId, firm.getPublicId(), firm.getName(), mandi.getNameEn(), mandi.getNameHi());
    }

    @Override
    @Transactional
    public ActiveFirmResult switchTo(SwitchFirmCommand command) {
        UserFirmView firm = firms.findOpenableFirm(command.actorUserId(), command.firmId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.FIRM_NOT_FOUND));
        firms.touchMembership(firm.firmId(), command.actorUserId(), clock.instant());
        return new ActiveFirmResult(firm.firmId(), firm.publicId(), firm.name(), firm.role());
    }

    private LedgerAccount saveAccount(Long firmId, Long actor, String code, String nameEn, AccountType type,
                                      String systemKey) {
        LedgerAccount account = new LedgerAccount();
        account.setFirmId(firmId);
        account.setCode(code);
        account.setNameEn(nameEn);
        account.setAccountType(type);
        account.setSystemKey(systemKey);
        account.setCreatedBy(actor);
        return ledger.saveAccount(account);
    }

    /** Returns the normalised firm mobile; the request DTO already checked required fields and formats. */
    private static String validate(CreateFirmCommand command) {
        List<FieldViolation> violations = new ArrayList<>();
        if (command.name() == null || command.name().isBlank()) {
            violations.add(new FieldViolation("name", FieldErrorCode.REQUIRED, "Firm name is required."));
        }
        String mobile = MobileNumber.normalise(command.mobile()).orElse(null);
        if (mobile == null) {
            violations.add(new FieldViolation("mobile", FieldErrorCode.INVALID_FORMAT, "Enter a 10-digit Indian mobile number."));
        }
        if (!violations.isEmpty()) {
            throw ApiException.invalid(violations);
        }
        return mobile;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
