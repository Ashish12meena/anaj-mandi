package com.mandi.application.service.ledger;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.GetMoneyAccountBookUseCase;
import com.mandi.application.port.in.dto.FarmerPaymentResult;
import com.mandi.application.port.in.dto.MoneyAccountBookQuery;
import com.mandi.application.port.in.dto.MoneyAccountBookResult;
import com.mandi.application.port.out.AccountLedgerLine;
import com.mandi.application.port.out.JournalRepositoryPort;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.application.port.out.MoneyRepositoryPort;
import com.mandi.application.port.out.OpeningBalanceRepositoryPort;
import com.mandi.application.port.out.PartyRepositoryPort;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.ledger.ExpenseCategory;
import com.mandi.domain.entity.ledger.MoneyAccount;
import com.mandi.domain.entity.money.Expense;
import com.mandi.domain.entity.money.Payment;
import com.mandi.domain.entity.opening.OpeningBalanceEntry;
import com.mandi.domain.entity.parties.Party;
import com.mandi.domain.enums.JournalSourceType;
import com.mandi.domain.enums.PaymentKind;
import com.mandi.domain.enums.Permission;

/**
 * A cash or bank book (PRD 13, 17.2): read from the journal lines on the account's own ledger
 * account, so it always agrees with the balance on the Cash &amp; Bank screen. Every line is there:
 * opening balance, payments and receipts, expenses (paid with the entry or later), owner money and
 * transfers; a cancellation shows as its own line on the original's date, the other way.
 * Each action needs its permission.
 */
@Service
class MoneyAccountBookService implements GetMoneyAccountBookUseCase {

    private final LedgerRepositoryPort ledger;
    private final JournalRepositoryPort journal;
    private final MoneyRepositoryPort money;
    private final PartyRepositoryPort parties;
    private final OpeningBalanceRepositoryPort openings;
    private final FirmAccess access;

    MoneyAccountBookService(LedgerRepositoryPort ledger, JournalRepositoryPort journal, MoneyRepositoryPort money,
                            PartyRepositoryPort parties, OpeningBalanceRepositoryPort openings, FirmAccess access) {
        this.ledger = ledger;
        this.journal = journal;
        this.money = money;
        this.parties = parties;
        this.openings = openings;
        this.access = access;
    }

    @Override
    @Transactional(readOnly = true)
    public MoneyAccountBookResult get(MoneyAccountBookQuery q) {
        Long firmId = q.firmId();
        access.require(firmId, q.actorUserId(), Permission.MONEY_VIEW);
        if (q.from() != null && q.to() != null && q.from().isAfter(q.to())) {
            throw ApiException.invalid(List.of(new FieldViolation("from", FieldErrorCode.OUT_OF_RANGE,
                    "The start date is after the end date.")));
        }
        List<MoneyAccount> all = ledger.findMoneyAccounts(firmId);
        MoneyAccount account = all.stream().filter(m -> m.getPublicId().equals(q.accountId())).findFirst()
                .orElseThrow(() -> ApiException.of(MandiErrorCode.MONEY_ACCOUNT_NOT_FOUND));
        long ledgerId = account.getLedgerAccountId();

        BigDecimal opening = q.from() == null ? BigDecimal.ZERO : journal.accountBalanceBefore(firmId, ledgerId, q.from());
        List<AccountLedgerLine> lines = journal.findAccountLines(firmId, ledgerId, q.from(), q.to());

        Map<Long, Payment> payments = byId(money.findPayments(firmId, sources(lines, JournalSourceType.PAYMENT)), Payment::getId);
        Map<Long, Expense> expenses = byId(money.findExpensesById(firmId, sources(lines, JournalSourceType.EXPENSE)), Expense::getId);
        // An expense paid later: its payment's line shows the expense.
        Map<Long, Expense> paidBy = money.findExpensesPaidBy(firmId, payments.values().stream()
                        .filter(p -> p.getKind() == PaymentKind.EXPENSE_PAYMENT).map(Payment::getId).toList())
                .stream().collect(Collectors.toMap(Expense::getPaymentId, Function.identity(), (a, b) -> a));
        Map<Long, OpeningBalanceEntry> openingEntries = byId(openings.findAllById(firmId,
                sources(lines, JournalSourceType.OPENING_BALANCE_ENTRY)), OpeningBalanceEntry::getId);
        Map<Long, Party> partyRows = byId(parties.findAllById(firmId, payments.values().stream().map(Payment::getPartyId)
                .filter(Objects::nonNull).distinct().toList()), Party::getId);
        Map<Long, MoneyAccount> accounts = byId(all, MoneyAccount::getId);
        Map<Long, ExpenseCategory> categories = byId(ledger.findCategories(firmId), ExpenseCategory::getId);

        List<MoneyAccountBookResult.Entry> entries = new ArrayList<>();
        BigDecimal balance = opening;
        for (AccountLedgerLine l : lines) {
            BigDecimal change = l.debit().subtract(l.credit());
            balance = balance.add(change);
            entries.add(entry(l, change.setScale(2), balance.setScale(2), account, payments, expenses, paidBy,
                    openingEntries, partyRows, accounts, categories));
        }
        BigDecimal now = ledger.balances(firmId, List.of(ledgerId)).getOrDefault(ledgerId, BigDecimal.ZERO);
        return new MoneyAccountBookResult(MoneyAccountService.toResult(account, now), q.from(), q.to(), opening.setScale(2),
                balance.setScale(2), entries);
    }

    private static MoneyAccountBookResult.Entry entry(AccountLedgerLine l, BigDecimal change, BigDecimal balance,
                                                      MoneyAccount account, Map<Long, Payment> payments,
                                                      Map<Long, Expense> expenses, Map<Long, Expense> paidBy,
                                                      Map<Long, OpeningBalanceEntry> openingEntries,
                                                      Map<Long, Party> partyRows, Map<Long, MoneyAccount> accounts,
                                                      Map<Long, ExpenseCategory> categories) {
        switch (l.sourceType()) {
            case PAYMENT -> {
                Payment p = payments.get(l.sourceId());
                if (p == null) {
                    break;
                }
                if (p.getKind() == PaymentKind.EXPENSE_PAYMENT) {
                    Expense e = paidBy.get(p.getId());
                    return new MoneyAccountBookResult.Entry(l.entryDate(), l.sourceType(), p.getKind(), l.reversal(),
                            e == null ? p.getVoucherNo() : e.getVoucherNo(), e == null ? p.getNotes() : expenseDetail(e, categories),
                            null, null, e == null ? p.getPublicId() : e.getPublicId(),
                            e == null ? p.getStatus() : e.getStatus(), change, balance);
                }
                Party party = p.getPartyId() == null ? null : partyRows.get(p.getPartyId());
                MoneyAccount other = null;
                if (p.getKind() == PaymentKind.ACCOUNT_TRANSFER) {
                    Long otherId = Objects.equals(p.getMoneyAccountId(), account.getId()) ? p.getToMoneyAccountId()
                            : p.getMoneyAccountId();
                    other = accounts.get(otherId);
                }
                return new MoneyAccountBookResult.Entry(l.entryDate(), l.sourceType(), p.getKind(), l.reversal(),
                        p.getVoucherNo(), p.getNotes(),
                        party == null ? null : new MoneyAccountBookResult.Party(party.getPublicId(), party.getName(), party.getPartyType()),
                        other == null ? null : new FarmerPaymentResult.Account(other.getPublicId(), other.getName(), other.getType()),
                        p.getPublicId(), p.getStatus(), change, balance);
            }
            case EXPENSE -> {
                Expense e = expenses.get(l.sourceId());
                if (e == null) {
                    break;
                }
                return new MoneyAccountBookResult.Entry(l.entryDate(), l.sourceType(), null, l.reversal(), e.getVoucherNo(),
                        expenseDetail(e, categories), null, null, e.getPublicId(), e.getStatus(), change, balance);
            }
            case OPENING_BALANCE_ENTRY -> {
                OpeningBalanceEntry o = openingEntries.get(l.sourceId());
                if (o == null) {
                    break;
                }
                return new MoneyAccountBookResult.Entry(l.entryDate(), l.sourceType(), null, l.reversal(), null, o.getNotes(),
                        null, null, o.getPublicId(), o.getStatus(), change, balance);
            }
            default -> {
                // Nothing else moves money (PRD 13.3); shown plainly if it ever does.
            }
        }
        return new MoneyAccountBookResult.Entry(l.entryDate(), l.sourceType(), null, l.reversal(), null, null, null, null,
                null, null, change, balance);
    }

    /** The payee, else the description, else the category's name. */
    private static String expenseDetail(Expense e, Map<Long, ExpenseCategory> categories) {
        if (e.getPayeeName() != null && !e.getPayeeName().isBlank()) {
            return e.getPayeeName();
        }
        if (e.getDescription() != null && !e.getDescription().isBlank()) {
            return e.getDescription();
        }
        ExpenseCategory c = categories.get(e.getExpenseCategoryId());
        return c == null ? null : c.getNameEn();
    }

    private static List<Long> sources(List<AccountLedgerLine> lines, JournalSourceType type) {
        return lines.stream().filter(l -> l.sourceType() == type).map(AccountLedgerLine::sourceId).distinct().toList();
    }

    private static <T> Map<Long, T> byId(Collection<T> rows, Function<T, Long> id) {
        return rows.stream().collect(Collectors.toMap(id, Function.identity(), (a, b) -> a));
    }
}
