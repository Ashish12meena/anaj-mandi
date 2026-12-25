package com.mandi.application.service.expense;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.CancelExpenseUseCase;
import com.mandi.application.port.in.PayExpenseUseCase;
import com.mandi.application.port.in.RecordExpenseUseCase;
import com.mandi.application.port.in.dto.CancelExpenseCommand;
import com.mandi.application.port.in.dto.ExpenseResult;
import com.mandi.application.port.in.dto.PayExpenseCommand;
import com.mandi.application.port.in.dto.RecordExpenseCommand;
import com.mandi.application.port.out.GodownRepositoryPort;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.application.port.out.MoneyRepositoryPort;
import com.mandi.application.port.out.PurchaseRepositoryPort;
import com.mandi.application.port.out.SaleRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.application.service.firm.DocumentNumberAllocator;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.application.service.ledger.JournalPoster;
import com.mandi.application.service.period.PeriodGuard;
import com.mandi.application.service.purchase.PurchaseFields;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.firm.Godown;
import com.mandi.domain.entity.ledger.ExpenseCategory;
import com.mandi.domain.entity.ledger.LedgerAccount;
import com.mandi.domain.entity.ledger.MoneyAccount;
import com.mandi.domain.entity.money.Expense;
import com.mandi.domain.entity.money.Payment;
import com.mandi.domain.entity.purchase.Purchase;
import com.mandi.domain.entity.sales.Sale;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.DocumentType;
import com.mandi.domain.enums.JournalSourceType;
import com.mandi.domain.enums.PaymentKind;
import com.mandi.domain.enums.PaymentMode;
import com.mandi.domain.enums.Permission;
import com.mandi.domain.policy.BusinessCalendar;
import com.mandi.infrastructure.config.properties.AppProperties;

/**
 * Expenses (PRD 15, 20.3), each in one transaction.
 *
 * <p><b>Recording</b>: the date is not after today and not locked; the category is
 * active; a related purchase or sale is confirmed, and must not already carry a charge paid by the
 * firm in the same category (PRD 15.4: that expense was made with the bill). It gets the next EXP
 * number and posts Dr the category's expense account / Cr the cash or bank account when paid now,
 * or Cr Expenses payable when not. Paid now, it also gets an expense payment (the next PAY number)
 * from that account, with no entry of its own: firm money changes once (PRD 15.3).
 *
 * <p><b>Paying</b> an unpaid one later, in full: the expense row is locked; the date is
 * not before the expense's, not after today and not locked. The payment posts Dr Expenses payable /
 * Cr the account. This also pays an unpaid charge paid by the firm on a purchase or sale.
 *
 * <p><b>Cancelling</b> (with a reason): not one made from a purchase's or sale's charge
 * line (cancel the bill). The expense and its payment are undone on their own dates
 * ({@link ExpenseCanceller}); both dates must be open.
 */
@Service
class ExpenseService implements RecordExpenseUseCase, PayExpenseUseCase, CancelExpenseUseCase {

    static final String ENTITY = "expense";
    private static final String EXPENSES_PAYABLE = "expenses_payable";

    private final LedgerRepositoryPort ledger;
    private final MoneyRepositoryPort money;
    private final PurchaseRepositoryPort purchases;
    private final SaleRepositoryPort sales;
    private final GodownRepositoryPort godowns;
    private final ExpenseViews views;
    private final ExpenseCanceller canceller;
    private final FirmAccess access;
    private final PeriodGuard periods;
    private final DocumentNumberAllocator numbers;
    private final JournalPoster journal;
    private final AuditRecorder audit;
    private final AppProperties properties;
    private final Clock clock;

    ExpenseService(LedgerRepositoryPort ledger, MoneyRepositoryPort money, PurchaseRepositoryPort purchases,
                   SaleRepositoryPort sales, GodownRepositoryPort godowns, ExpenseViews views, ExpenseCanceller canceller,
                   FirmAccess access, PeriodGuard periods, DocumentNumberAllocator numbers, JournalPoster journal,
                   AuditRecorder audit, AppProperties properties, Clock clock) {
        this.ledger = ledger;
        this.money = money;
        this.purchases = purchases;
        this.sales = sales;
        this.godowns = godowns;
        this.views = views;
        this.canceller = canceller;
        this.access = access;
        this.periods = periods;
        this.numbers = numbers;
        this.journal = journal;
        this.audit = audit;
        this.properties = properties;
        this.clock = clock;
    }

    // ---- record ----------------------------------------------------------------

    @Override
    @Transactional
    public ExpenseResult record(RecordExpenseCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        access.require(firmId, actor, Permission.EXPENSE_RECORD);

        List<FieldViolation> problems = new ArrayList<>();
        date(problems, "expenseDate", c.expenseDate());
        if (c.categoryId() == null) {
            problems.add(new FieldViolation("categoryId", FieldErrorCode.REQUIRED, "Choose the category."));
        }
        BigDecimal amount = amount(problems, c.amount());
        String payee = PurchaseFields.text(problems, "payeeName", c.payeeName(), false);
        String description = PurchaseFields.text(problems, "description", c.description(), true);
        boolean paidNow = Boolean.TRUE.equals(c.paidNow());
        String reference = null;
        if (c.paidNow() == null) {
            problems.add(new FieldViolation("paidNow", FieldErrorCode.REQUIRED, "Say whether it was paid now."));
        } else if (paidNow) {
            paymentFields(problems, c.moneyAccountId(), c.mode());
            reference = PurchaseFields.text(problems, "reference", c.reference(), false);
        }
        if (c.purchaseId() != null && c.saleId() != null) {
            problems.add(new FieldViolation("saleId", FieldErrorCode.INVALID_FORMAT, "Choose a purchase or a sale, not both."));
        }
        PurchaseFields.throwIfAny(problems);

        LocalDate date = c.expenseDate();
        periods.requireOpen(firmId, date);
        ExpenseCategory category = ledger.findCategory(firmId, c.categoryId()).filter(ExpenseCategory::isActive)
                .orElseThrow(() -> ApiException.of(MandiErrorCode.EXPENSE_CATEGORY_NOT_FOUND));
        Purchase purchase = null;
        if (c.purchaseId() != null) {
            purchase = purchases.find(firmId, c.purchaseId())
                    .orElseThrow(() -> ApiException.of(MandiErrorCode.PURCHASE_NOT_FOUND));
            if (!purchase.isConfirmed()) {
                throw ApiException.of(MandiErrorCode.PURCHASE_NOT_CONFIRMED);
            }
            notOnBill(money.findExpensesOfPurchase(firmId, purchase.getId()), category);
        }
        Sale sale = null;
        if (c.saleId() != null) {
            sale = sales.find(firmId, c.saleId()).orElseThrow(() -> ApiException.of(MandiErrorCode.SALE_NOT_FOUND));
            if (!sale.isConfirmed()) {
                throw ApiException.of(MandiErrorCode.SALE_NOT_CONFIRMED);
            }
            notOnBill(money.findExpensesOfSale(firmId, sale.getId()), category);
        }
        Godown godown = c.godownId() == null ? null : godowns.find(firmId, c.godownId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.GODOWN_NOT_FOUND));
        MoneyAccount account = paidNow ? activeAccount(firmId, c) : null;

        // The payment number first, as a purchase's charges take them, so two sequences lock in one order.
        DocumentNumberAllocator.Allocated payVoucher = paidNow ? numbers.next(firmId, DocumentType.PAYMENT, date, actor) : null;
        DocumentNumberAllocator.Allocated voucher = numbers.next(firmId, DocumentType.EXPENSE, date, actor);
        Payment payment = null;
        if (paidNow) {
            payment = payment(firmId, payVoucher, date, account, amount, c.mode(), reference,
                    "Expense " + voucher.number(), actor);
        }

        Expense e = new Expense();
        e.setFirmId(firmId);
        e.setVoucherNo(voucher.number());
        e.setFinancialYear(voucher.financialYear());
        e.setExpenseDate(date);
        e.setExpenseCategoryId(category.getId());
        e.setAmount(amount);
        e.setPayeeName(payee);
        e.setPurchaseId(purchase == null ? null : purchase.getId());
        e.setSaleId(sale == null ? null : sale.getId());
        e.setGodownId(godown == null ? null : godown.getId());
        e.setDescription(description);
        e.setCreatedBy(actor);
        e.setUpdatedBy(actor);
        if (payment != null) {
            e.paidBy(payment.getId(), actor);
        }
        e = money.saveExpense(e);

        long credit = account != null ? account.getLedgerAccountId() : system(firmId, EXPENSES_PAYABLE).getId();
        journal.post(firmId, date, JournalSourceType.EXPENSE, e.getId(), narration(e, category), actor, List.of(
                JournalPoster.Line.debit(category.getLedgerAccountId(), null, amount),
                JournalPoster.Line.credit(credit, null, amount)));

        periods.recordedChange(firmId, date);
        audit.record(firmId, actor, ENTITY, e.getId(), AuditAction.CREATE, null, summary(e, category, payment, account), null);
        return views.one(firmId, e);
    }

    /** PRD 15.4: a charge the firm paid on the bill already made this expense. */
    private static void notOnBill(List<Expense> charges, ExpenseCategory category) {
        if (charges.stream().anyMatch(x -> x.isActive() && x.getExpenseCategoryId().equals(category.getId()))) {
            throw ApiException.of(MandiErrorCode.EXPENSE_ALREADY_ON_BILL);
        }
    }

    // ---- pay -------------------------------------------------------------------

    @Override
    @Transactional
    public ExpenseResult pay(PayExpenseCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        access.require(firmId, actor, Permission.EXPENSE_PAY);

        List<FieldViolation> problems = new ArrayList<>();
        date(problems, "paymentDate", c.paymentDate());
        paymentFields(problems, c.moneyAccountId(), c.mode());
        String reference = PurchaseFields.text(problems, "reference", c.reference(), false);
        PurchaseFields.throwIfAny(problems);

        Expense e = money.lockExpense(firmId, c.expenseId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.EXPENSE_NOT_FOUND));
        if (!e.isActive()) {
            throw ApiException.of(MandiErrorCode.EXPENSE_CANCELLED);
        }
        if (e.isPaid()) {
            throw ApiException.of(MandiErrorCode.EXPENSE_ALREADY_PAID);
        }
        LocalDate date = c.paymentDate();
        if (date.isBefore(e.getExpenseDate())) {
            throw PurchaseFields.invalid("paymentDate", FieldErrorCode.OUT_OF_RANGE,
                    "The payment cannot be dated before the expense.");
        }
        periods.requireOpen(firmId, date);
        MoneyAccount account = ledger.findMoneyAccount(firmId, c.moneyAccountId()).filter(MoneyAccount::isActive)
                .orElseThrow(() -> ApiException.of(MandiErrorCode.MONEY_ACCOUNT_NOT_FOUND));

        DocumentNumberAllocator.Allocated voucher = numbers.next(firmId, DocumentType.PAYMENT, date, actor);
        Payment payment = payment(firmId, voucher, date, account, e.getAmount(), c.mode(), reference,
                "Expense " + e.getVoucherNo(), actor);
        journal.post(firmId, date, JournalSourceType.PAYMENT, payment.getId(),
                "Payment " + payment.getVoucherNo() + " for expense " + e.getVoucherNo(), actor, List.of(
                        JournalPoster.Line.debit(system(firmId, EXPENSES_PAYABLE).getId(), null, e.getAmount()),
                        JournalPoster.Line.credit(account.getLedgerAccountId(), null, e.getAmount())));
        e.paidBy(payment.getId(), actor);
        e = money.saveExpense(e);

        periods.recordedChange(firmId, date);
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("paymentStatus", "paid");
        after.put("paymentVoucherNo", payment.getVoucherNo());
        after.put("paymentDate", date.toString());
        after.put("account", account.getName());
        after.put("mode", payment.getMode().name().toLowerCase(Locale.ROOT));
        audit.record(firmId, actor, ENTITY, e.getId(), AuditAction.UPDATE, Map.of("paymentStatus", "unpaid"), after, null);
        return views.one(firmId, e);
    }

    // ---- cancel ----------------------------------------------------------------

    @Override
    @Transactional
    public ExpenseResult cancel(CancelExpenseCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        access.require(firmId, actor, Permission.EXPENSE_CANCEL);
        String reason = PurchaseFields.tidy(c.reason());
        if (reason == null) {
            throw PurchaseFields.invalid("reason", FieldErrorCode.REQUIRED, "Give a reason for cancelling.");
        }
        if (reason.length() > PurchaseFields.MAX_TEXT) {
            throw PurchaseFields.invalid("reason", FieldErrorCode.TOO_LONG, "The reason is too long.");
        }

        Expense e = money.lockExpense(firmId, c.expenseId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.EXPENSE_NOT_FOUND));
        if (!e.isActive()) {
            throw ApiException.of(MandiErrorCode.EXPENSE_CANCELLED);
        }
        if (e.isFromBill()) {
            throw ApiException.of(MandiErrorCode.EXPENSE_FROM_BILL);
        }
        List<Expense> one = List.of(e);
        canceller.requireOpen(firmId, one);
        Payment paidBy = e.getPaymentId() == null ? null : money.findPayments(firmId, List.of(e.getPaymentId())).getFirst();
        Map<String, Object> before = Map.of("status", "active", "amount", e.getAmount().toPlainString(),
                "paymentStatus", e.isPaid() ? "paid" : "unpaid");
        canceller.cancel(firmId, one, reason, actor, clock.instant());

        periods.recordedChange(firmId, e.getExpenseDate());
        if (paidBy != null) {
            periods.recordedChange(firmId, paidBy.getPaymentDate());
        }
        audit.record(firmId, actor, ENTITY, e.getId(), AuditAction.CANCEL, before, Map.of("status", "cancelled"), reason);
        return views.one(firmId, money.findExpense(firmId, c.expenseId()).orElseThrow());
    }

    // ---- shared ----------------------------------------------------------------

    private void date(List<FieldViolation> problems, String field, LocalDate date) {
        LocalDate today = BusinessCalendar.today(clock.instant(), properties.businessTimeZone());
        if (date == null) {
            problems.add(new FieldViolation(field, FieldErrorCode.REQUIRED, "Enter the date."));
        } else if (date.isAfter(today)) {
            problems.add(new FieldViolation(field, FieldErrorCode.OUT_OF_RANGE, "The date cannot be later than today."));
        }
    }

    private static BigDecimal amount(List<FieldViolation> problems, BigDecimal value) {
        if (value == null) {
            problems.add(new FieldViolation("amount", FieldErrorCode.REQUIRED, "Enter the amount."));
            return null;
        }
        return PurchaseFields.decimal(problems, "amount", value, 2, BigDecimal.ZERO, true, PurchaseFields.MAX_AMOUNT,
                "Enter an amount above zero.");
    }

    private static void paymentFields(List<FieldViolation> problems, UUID accountId, PaymentMode mode) {
        if (accountId == null) {
            problems.add(new FieldViolation("moneyAccountId", FieldErrorCode.REQUIRED, "Choose the cash or bank account."));
        }
        if (mode == null) {
            problems.add(new FieldViolation("mode", FieldErrorCode.REQUIRED, "Choose how it was paid."));
        }
    }

    private MoneyAccount activeAccount(long firmId, RecordExpenseCommand c) {
        return ledger.findMoneyAccount(firmId, c.moneyAccountId()).filter(MoneyAccount::isActive)
                .orElseThrow(() -> ApiException.of(MandiErrorCode.MONEY_ACCOUNT_NOT_FOUND));
    }

    private Payment payment(long firmId, DocumentNumberAllocator.Allocated voucher, LocalDate date, MoneyAccount account,
                            BigDecimal amount, PaymentMode mode, String reference, String notes,
                            Long actor) {
        Payment p = new Payment();
        p.setFirmId(firmId);
        p.setVoucherNo(voucher.number());
        p.setFinancialYear(voucher.financialYear());
        p.setPaymentDate(date);
        p.setKind(PaymentKind.EXPENSE_PAYMENT);
        p.setMoneyAccountId(account.getId());
        p.setAmount(amount);
        p.setMode(mode);
        p.setReference(reference);
        p.setNotes(notes);
        p.setCreatedBy(actor);
        p.setUpdatedBy(actor);
        return money.savePayment(p);
    }

    private static String narration(Expense e, ExpenseCategory category) {
        return "Expense " + e.getVoucherNo() + ", " + category.getNameEn()
                + (e.getPayeeName() == null ? "" : ", " + e.getPayeeName());
    }

    private static Map<String, Object> summary(Expense e, ExpenseCategory category, Payment payment, MoneyAccount account) {
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("voucherNo", e.getVoucherNo());
        s.put("date", e.getExpenseDate().toString());
        s.put("category", category.getNameEn());
        s.put("amount", e.getAmount().toPlainString());
        if (e.getPayeeName() != null) {
            s.put("payee", e.getPayeeName());
        }
        s.put("paymentStatus", payment == null ? "unpaid" : "paid");
        if (payment != null) {
            s.put("paymentVoucherNo", payment.getVoucherNo());
            s.put("account", account.getName());
            s.put("mode", payment.getMode().name().toLowerCase(Locale.ROOT));
        }
        return s;
    }

    private LedgerAccount system(long firmId, String key) {
        return ledger.findSystemAccount(firmId, key)
                .orElseThrow(() -> new IllegalStateException("Firm " + firmId + " has no " + key + " account"));
    }
}
