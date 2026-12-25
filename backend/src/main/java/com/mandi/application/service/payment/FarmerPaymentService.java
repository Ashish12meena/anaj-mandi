package com.mandi.application.service.payment;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.CancelFarmerPaymentUseCase;
import com.mandi.application.port.in.RecordFarmerPaymentUseCase;
import com.mandi.application.port.in.dto.CancelFarmerPaymentCommand;
import com.mandi.application.port.in.dto.FarmerPaymentResult;
import com.mandi.application.port.in.dto.RecordFarmerPaymentCommand;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.application.port.out.MoneyRepositoryPort;
import com.mandi.application.port.out.OpeningBalanceRepositoryPort;
import com.mandi.application.port.out.PartyRepositoryPort;
import com.mandi.application.port.out.PurchaseRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.application.service.firm.DocumentNumberAllocator;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.application.service.ledger.JournalPoster;
import com.mandi.application.service.period.PeriodGuard;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.ledger.LedgerAccount;
import com.mandi.domain.entity.ledger.MoneyAccount;
import com.mandi.domain.entity.money.Payment;
import com.mandi.domain.entity.money.PaymentAllocation;
import com.mandi.domain.entity.parties.Party;
import com.mandi.domain.entity.purchase.Purchase;
import com.mandi.domain.enums.AllocationStatus;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.DocumentType;
import com.mandi.domain.enums.JournalSourceType;
import com.mandi.domain.enums.PartyType;
import com.mandi.domain.enums.PaymentKind;
import com.mandi.domain.enums.PaymentTargetType;
import com.mandi.domain.enums.Permission;
import com.mandi.domain.policy.BusinessCalendar;
import com.mandi.infrastructure.config.properties.AppProperties;

/**
 * Paying a farmer (PRD 12.2-12.3, 20.3), each in one transaction.
 *
 * <p><b>Recording</b> (owner or staff): the date is not after today and not locked; the farmer is
 * active; the cash or bank account is active. The farmer row is locked first, so two payments to
 * one farmer take turns, then the farmer's open bills (db/migration/V1_11__money.sql: the target, then the
 * payment). The payment gets the next PAY voucher number and posts Dr Farmer payable (the farmer) /
 * Cr the account. It is applied to the bills the user chose, or, when none were chosen, to the
 * oldest dues first (an opening balance, then purchases by date); never more than a bill's
 * outstanding amount nor, in all, than the payment. The rest is an advance: the farmer's balance
 * goes below zero and the next purchase confirmed for them takes it. An account may go below zero:
 * the screen warns first (PRD 13.4).
 *
 * <p><b>Cancelling</b> (with a reason, while its date is open): the payment row is
 * locked, then the bills it settled; the entry is reversed on the payment's date, its allocations
 * are released so those bills are owed again, and the payment stays, marked cancelled.
 */
@Service
class FarmerPaymentService implements RecordFarmerPaymentUseCase, CancelFarmerPaymentUseCase {

    static final String ENTITY = "payment";
    static final BigDecimal MAX_AMOUNT = new BigDecimal("999999999999.99");
    private static final int MAX_REFERENCE = 100;
    private static final int MAX_NOTES = 2000;
    private static final int MAX_REASON = 500;

    private final PartyRepositoryPort parties;
    private final LedgerRepositoryPort ledger;
    private final MoneyRepositoryPort money;
    private final PurchaseRepositoryPort purchases;
    private final OpeningBalanceRepositoryPort openings;
    private final FarmerBills bills;
    private final FarmerPaymentViews views;
    private final FirmAccess access;
    private final PeriodGuard periods;
    private final DocumentNumberAllocator numbers;
    private final JournalPoster journal;
    private final AuditRecorder audit;
    private final AppProperties properties;
    private final Clock clock;

    FarmerPaymentService(PartyRepositoryPort parties, LedgerRepositoryPort ledger, MoneyRepositoryPort money,
                         PurchaseRepositoryPort purchases, OpeningBalanceRepositoryPort openings, FarmerBills bills,
                         FarmerPaymentViews views, FirmAccess access, PeriodGuard periods,
                         DocumentNumberAllocator numbers, JournalPoster journal, AuditRecorder audit,
                         AppProperties properties, Clock clock) {
        this.parties = parties;
        this.ledger = ledger;
        this.money = money;
        this.purchases = purchases;
        this.openings = openings;
        this.bills = bills;
        this.views = views;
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
    public FarmerPaymentResult record(RecordFarmerPaymentCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        access.require(firmId, actor, Permission.FARMER_PAYMENT_RECORD);

        List<FieldViolation> problems = new ArrayList<>();
        LocalDate today = BusinessCalendar.today(clock.instant(), properties.businessTimeZone());
        if (c.farmerId() == null) {
            problems.add(new FieldViolation("farmerId", FieldErrorCode.REQUIRED, "Choose the farmer."));
        }
        if (c.paymentDate() == null) {
            problems.add(new FieldViolation("paymentDate", FieldErrorCode.REQUIRED, "Enter the date."));
        } else if (c.paymentDate().isAfter(today)) {
            problems.add(new FieldViolation("paymentDate", FieldErrorCode.OUT_OF_RANGE, "The date cannot be later than today."));
        }
        BigDecimal amount = amount(problems, "amount", c.amount(), "Enter the amount paid.");
        if (c.moneyAccountId() == null) {
            problems.add(new FieldViolation("moneyAccountId", FieldErrorCode.REQUIRED, "Choose the cash or bank account."));
        }
        if (c.mode() == null) {
            problems.add(new FieldViolation("mode", FieldErrorCode.REQUIRED, "Choose how it was paid."));
        }
        String reference = text(problems, "reference", c.reference(), MAX_REFERENCE, false);
        String notes = text(problems, "notes", c.notes(), MAX_NOTES, true);
        Map<UUID, BigDecimal> chosen = c.allocations() == null ? null : chosen(problems, c.allocations(), amount);
        throwIfAny(problems);

        LocalDate date = c.paymentDate();
        periods.requireOpen(firmId, date);
        Party farmer = parties.findForUpdate(firmId, PartyType.FARMER, c.farmerId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.PARTY_NOT_FOUND));
        if (!farmer.isActive()) {
            throw ApiException.of(MandiErrorCode.PARTY_INACTIVE);
        }
        MoneyAccount account = ledger.findMoneyAccount(firmId, c.moneyAccountId()).filter(MoneyAccount::isActive)
                .orElseThrow(() -> ApiException.of(MandiErrorCode.MONEY_ACCOUNT_NOT_FOUND));

        List<FarmerBills.Bill> open = bills.lockOpen(firmId, farmer.getId());
        Map<FarmerBills.Bill, BigDecimal> apply = chosen == null ? oldestFirst(open, amount) : asChosen(open, chosen);

        DocumentNumberAllocator.Allocated voucher = numbers.next(firmId, DocumentType.PAYMENT, date, actor);
        Payment payment = new Payment();
        payment.setFirmId(firmId);
        payment.setVoucherNo(voucher.number());
        payment.setFinancialYear(voucher.financialYear());
        payment.setPaymentDate(date);
        payment.setKind(PaymentKind.FARMER_PAYMENT);
        payment.setMoneyAccountId(account.getId());
        payment.setPartyId(farmer.getId());
        payment.setAmount(amount);
        payment.setMode(c.mode());
        payment.setReference(reference);
        payment.setNotes(notes);
        payment.setCreatedBy(actor);
        payment.setUpdatedBy(actor);
        payment = money.savePayment(payment);

        journal.post(firmId, date, JournalSourceType.PAYMENT, payment.getId(),
                "Payment " + payment.getVoucherNo() + " to " + farmer.getName(), actor, List.of(
                        JournalPoster.Line.debit(system(firmId, JournalPoster.FARMER_PAYABLE).getId(), farmer.getId(), amount),
                        JournalPoster.Line.credit(account.getLedgerAccountId(), null, amount)));

        List<Long> paidPurchases = new ArrayList<>();
        for (Map.Entry<FarmerBills.Bill, BigDecimal> e : apply.entrySet()) {
            FarmerBills.Bill bill = e.getKey();
            PaymentAllocation a = new PaymentAllocation();
            a.setFirmId(firmId);
            a.setPaymentId(payment.getId());
            if (bill.kind() == PaymentTargetType.PURCHASE) {
                a.setPurchaseId(bill.id());
                paidPurchases.add(bill.id());
            } else {
                a.setOpeningBalanceEntryId(bill.id());
            }
            a.setAmount(e.getValue());
            a.setAllocationDate(date);
            a.setCreatedBy(actor);
            a.setUpdatedBy(actor);
            money.saveAllocation(a);
        }
        refreshPaymentStatus(purchases, firmId, paidPurchases, actor);

        periods.recordedChange(firmId, date);
        audit.record(firmId, actor, ENTITY, payment.getId(), AuditAction.CREATE, null, summary(payment, farmer, apply), null);
        return views.one(firmId, payment);
    }

    /** The user's choice: each bill must be one of this farmer's open bills, and not paid beyond what is due. */
    private static Map<FarmerBills.Bill, BigDecimal> asChosen(List<FarmerBills.Bill> open, Map<UUID, BigDecimal> chosen) {
        Map<UUID, FarmerBills.Bill> byId = open.stream()
                .collect(Collectors.toMap(FarmerBills.Bill::publicId, Function.identity()));
        Map<FarmerBills.Bill, BigDecimal> apply = new LinkedHashMap<>();
        for (Map.Entry<UUID, BigDecimal> e : chosen.entrySet()) {
            FarmerBills.Bill bill = byId.get(e.getKey());
            if (bill == null) {
                throw ApiException.of(MandiErrorCode.BILL_NOT_OPEN);
            }
            if (e.getValue().compareTo(bill.outstanding()) > 0) {
                throw ApiException.of(MandiErrorCode.ALLOCATION_MORE_THAN_DUE);
            }
            apply.put(bill, e.getValue());
        }
        return apply;
    }

    /** PRD 12.3: the oldest dues first, until the payment runs out; the rest is an advance. */
    static Map<FarmerBills.Bill, BigDecimal> oldestFirst(List<FarmerBills.Bill> open, BigDecimal amount) {
        Map<FarmerBills.Bill, BigDecimal> apply = new LinkedHashMap<>();
        BigDecimal left = amount;
        for (FarmerBills.Bill bill : open.stream().sorted(FarmerBills.OLDEST_FIRST).toList()) {
            if (left.signum() <= 0) {
                break;
            }
            BigDecimal part = left.min(bill.outstanding());
            if (part.signum() > 0) {
                apply.put(bill, part);
                left = left.subtract(part);
            }
        }
        return apply;
    }

    /** The allocations sent: each a bill once, an amount above zero, together not more than the payment. */
    private static Map<UUID, BigDecimal> chosen(List<FieldViolation> problems, List<RecordFarmerPaymentCommand.Allocation> sent,
                                                BigDecimal amount) {
        Map<UUID, BigDecimal> chosen = new LinkedHashMap<>();
        Set<UUID> seen = new HashSet<>();
        BigDecimal total = BigDecimal.ZERO;
        for (int i = 0; i < sent.size(); i++) {
            RecordFarmerPaymentCommand.Allocation a = sent.get(i);
            String field = "allocations[" + i + "]";
            if (a == null || a.billId() == null) {
                problems.add(new FieldViolation(field + ".billId", FieldErrorCode.REQUIRED, "Choose the bill."));
                continue;
            }
            if (!seen.add(a.billId())) {
                problems.add(new FieldViolation(field + ".billId", FieldErrorCode.INVALID_FORMAT, "This bill is listed twice."));
                continue;
            }
            BigDecimal part = amount(problems, field + ".amount", a.amount(), "Enter the amount for this bill.");
            if (part != null) {
                chosen.put(a.billId(), part);
                total = total.add(part);
            }
        }
        if (amount != null && total.compareTo(amount) > 0) {
            throw ApiException.of(MandiErrorCode.ALLOCATION_MORE_THAN_PAYMENT);
        }
        return chosen;
    }

    // ---- cancel ----------------------------------------------------------------

    @Override
    @Transactional
    public FarmerPaymentResult cancel(CancelFarmerPaymentCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        access.require(firmId, actor, Permission.FARMER_PAYMENT_CANCEL);
        List<FieldViolation> problems = new ArrayList<>();
        String reason = text(problems, "reason", c.reason(), MAX_REASON, false);
        if (reason == null && problems.isEmpty()) {
            problems.add(new FieldViolation("reason", FieldErrorCode.REQUIRED, "Give a reason for cancelling."));
        }
        throwIfAny(problems);

        Payment payment = money.lockPayment(firmId, PaymentKind.FARMER_PAYMENT, c.paymentId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.PAYMENT_NOT_FOUND));
        if (!payment.isActive()) {
            throw ApiException.of(MandiErrorCode.PAYMENT_CANCELLED);
        }
        periods.requireOpen(firmId, payment.getPaymentDate());
        long paymentId = payment.getId();
        List<PaymentAllocation> active = money.findAllocations(firmId, List.of(paymentId)).stream()
                .filter(a -> a.getStatus() == AllocationStatus.ACTIVE).toList();
        List<Long> purchaseIds = active.stream().map(PaymentAllocation::getPurchaseId)
                .filter(java.util.Objects::nonNull).distinct().toList();
        // The bills it settled, in id order, so a payment recorded for the farmer meanwhile waits.
        purchases.lockAllById(firmId, purchaseIds);
        openings.lockAllById(firmId, active.stream().map(PaymentAllocation::getOpeningBalanceEntryId)
                .filter(java.util.Objects::nonNull).distinct().toList());

        Instant now = clock.instant();
        Map<String, Object> before = Map.of("status", "active", "amount", payment.getAmount().toPlainString());
        journal.reverse(firmId, JournalSourceType.PAYMENT, paymentId, "Cancelled: " + reason, actor);
        payment.cancel(actor, now, reason);
        payment = money.savePayment(payment);
        money.releasePaymentAllocations(firmId, paymentId, actor, now);
        refreshPaymentStatus(purchases, firmId, purchaseIds, actor);

        periods.recordedChange(firmId, payment.getPaymentDate());
        audit.record(firmId, actor, ENTITY, paymentId, AuditAction.CANCEL, before, Map.of("status", "cancelled"), reason);
        Payment done = money.findPayment(firmId, PaymentKind.FARMER_PAYMENT, c.paymentId()).orElseThrow();
        return views.one(firmId, done);
    }

    // ---- shared ----------------------------------------------------------------

    /** A purchase's payment status follows what its active allocations and approved deductions settle (PRD 12.2, 12.6). */
    static void refreshPaymentStatus(PurchaseRepositoryPort purchases, long firmId, List<Long> purchaseIds, Long actor) {
        if (purchaseIds.isEmpty()) {
            return;
        }
        Map<Long, BigDecimal> paid = purchases.settledAmounts(firmId, purchaseIds);
        for (Purchase p : purchases.findAllById(firmId, purchaseIds)) {
            if (p.isConfirmed()) {
                p.paid(paid.getOrDefault(p.getId(), BigDecimal.ZERO));
                p.setUpdatedBy(actor);
                purchases.save(p);
            }
        }
    }

    private static Map<String, Object> summary(Payment p, Party farmer, Map<FarmerBills.Bill, BigDecimal> apply) {
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("voucherNo", p.getVoucherNo());
        s.put("date", p.getPaymentDate().toString());
        s.put("farmer", farmer.getName());
        s.put("amount", p.getAmount().toPlainString());
        s.put("mode", p.getMode().name().toLowerCase(java.util.Locale.ROOT));
        Map<String, String> applied = new LinkedHashMap<>();
        apply.forEach((bill, part) -> applied.put(bill.ref() == null ? "opening balance" : bill.ref(), part.toPlainString()));
        s.put("applied", applied);
        return s;
    }

    private LedgerAccount system(long firmId, String key) {
        return ledger.findSystemAccount(firmId, key)
                .orElseThrow(() -> new IllegalStateException("Firm " + firmId + " has no " + key + " account"));
    }

    /** Rupees and paise above zero, at most {@link #MAX_AMOUNT}; null (with a violation) when missing or wrong. */
    static BigDecimal amount(List<FieldViolation> problems, String field, BigDecimal value, String missing) {
        if (value == null) {
            problems.add(new FieldViolation(field, FieldErrorCode.REQUIRED, missing));
            return null;
        }
        if (value.stripTrailingZeros().scale() > 2) {
            problems.add(new FieldViolation(field, FieldErrorCode.INVALID_FORMAT, "Enter rupees and paise, at most 2 decimal places."));
            return null;
        }
        if (value.signum() <= 0 || value.compareTo(MAX_AMOUNT) > 0) {
            problems.add(new FieldViolation(field, FieldErrorCode.OUT_OF_RANGE, "Enter an amount above zero."));
            return null;
        }
        return value.setScale(2);
    }

    /** Trimmed (one line: inner spaces collapsed); blank = null. */
    static String text(List<FieldViolation> problems, String field, String value, int max, boolean multiline) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String t = multiline ? value.strip() : value.strip().replaceAll("\\s+", " ");
        if (t.length() > max) {
            problems.add(new FieldViolation(field, FieldErrorCode.TOO_LONG, "This is too long."));
            return null;
        }
        return t;
    }

    static void throwIfAny(List<FieldViolation> problems) {
        if (!problems.isEmpty()) {
            throw ApiException.invalid(problems);
        }
    }
}
