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
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.CancelClientReceiptUseCase;
import com.mandi.application.port.in.RecordClientReceiptUseCase;
import com.mandi.application.port.in.dto.CancelClientReceiptCommand;
import com.mandi.application.port.in.dto.ClientReceiptResult;
import com.mandi.application.port.in.dto.RecordClientReceiptCommand;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.application.port.out.MoneyRepositoryPort;
import com.mandi.application.port.out.OpeningBalanceRepositoryPort;
import com.mandi.application.port.out.PartyRepositoryPort;
import com.mandi.application.port.out.SaleRepositoryPort;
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
import com.mandi.domain.entity.sales.Sale;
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
 * Money received from a client (PRD 14.6, 20.3), each in one transaction; the twin of
 * {@link FarmerPaymentService}.
 *
 * <p><b>Recording</b> (owner or staff): the date is not after today and not locked; the client is
 * active; the cash or bank account is active. The client row is locked first, so two receipts from
 * one client take turns, then the client's open bills. The receipt gets the next RCT voucher number
 * and posts Dr the account / Cr Client receivable (the client). It is applied to the bills the user
 * chose, or, when none were chosen, to the oldest dues first (an opening balance, then sales by
 * date); never more than a bill's outstanding amount nor, in all, than the receipt. The rest is an
 * advance: the client's balance goes below zero and the next sale confirmed for them takes it.
 *
 * <p><b>Cancelling</b> (with a reason, while its date is open): the receipt row is
 * locked, then the bills it settled; the entry is reversed on the receipt's date, its allocations
 * are released so those bills are owed again, and the receipt stays, marked cancelled.
 */
@Service
class ClientReceiptService implements RecordClientReceiptUseCase, CancelClientReceiptUseCase {

    static final String ENTITY = "receipt";
    private static final int MAX_REFERENCE = 100;
    private static final int MAX_NOTES = 2000;
    private static final int MAX_REASON = 500;

    private final PartyRepositoryPort parties;
    private final LedgerRepositoryPort ledger;
    private final MoneyRepositoryPort money;
    private final SaleRepositoryPort sales;
    private final OpeningBalanceRepositoryPort openings;
    private final ClientBills bills;
    private final ClientReceiptViews views;
    private final FirmAccess access;
    private final PeriodGuard periods;
    private final DocumentNumberAllocator numbers;
    private final JournalPoster journal;
    private final AuditRecorder audit;
    private final AppProperties properties;
    private final Clock clock;

    ClientReceiptService(PartyRepositoryPort parties, LedgerRepositoryPort ledger, MoneyRepositoryPort money,
                         SaleRepositoryPort sales, OpeningBalanceRepositoryPort openings, ClientBills bills,
                         ClientReceiptViews views, FirmAccess access, PeriodGuard periods,
                         DocumentNumberAllocator numbers, JournalPoster journal, AuditRecorder audit,
                         AppProperties properties, Clock clock) {
        this.parties = parties;
        this.ledger = ledger;
        this.money = money;
        this.sales = sales;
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
    public ClientReceiptResult record(RecordClientReceiptCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        access.require(firmId, actor, Permission.CLIENT_RECEIPT_RECORD);

        List<FieldViolation> problems = new ArrayList<>();
        LocalDate today = BusinessCalendar.today(clock.instant(), properties.businessTimeZone());
        if (c.clientId() == null) {
            problems.add(new FieldViolation("clientId", FieldErrorCode.REQUIRED, "Choose the client."));
        }
        if (c.receiptDate() == null) {
            problems.add(new FieldViolation("receiptDate", FieldErrorCode.REQUIRED, "Enter the date."));
        } else if (c.receiptDate().isAfter(today)) {
            problems.add(new FieldViolation("receiptDate", FieldErrorCode.OUT_OF_RANGE, "The date cannot be later than today."));
        }
        BigDecimal amount = FarmerPaymentService.amount(problems, "amount", c.amount(), "Enter the amount received.");
        if (c.moneyAccountId() == null) {
            problems.add(new FieldViolation("moneyAccountId", FieldErrorCode.REQUIRED, "Choose the cash or bank account."));
        }
        if (c.mode() == null) {
            problems.add(new FieldViolation("mode", FieldErrorCode.REQUIRED, "Choose how it was received."));
        }
        String reference = FarmerPaymentService.text(problems, "reference", c.reference(), MAX_REFERENCE, false);
        String notes = FarmerPaymentService.text(problems, "notes", c.notes(), MAX_NOTES, true);
        Map<UUID, BigDecimal> chosen = c.allocations() == null ? null : chosen(problems, c.allocations(), amount);
        FarmerPaymentService.throwIfAny(problems);

        LocalDate date = c.receiptDate();
        periods.requireOpen(firmId, date);
        Party client = parties.findForUpdate(firmId, PartyType.CLIENT, c.clientId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.PARTY_NOT_FOUND));
        if (!client.isActive()) {
            throw ApiException.of(MandiErrorCode.PARTY_INACTIVE);
        }
        MoneyAccount account = ledger.findMoneyAccount(firmId, c.moneyAccountId()).filter(MoneyAccount::isActive)
                .orElseThrow(() -> ApiException.of(MandiErrorCode.MONEY_ACCOUNT_NOT_FOUND));

        List<ClientBills.Bill> open = bills.lockOpen(firmId, client.getId());
        Map<ClientBills.Bill, BigDecimal> apply = chosen == null ? oldestFirst(open, amount) : asChosen(open, chosen);

        DocumentNumberAllocator.Allocated voucher = numbers.next(firmId, DocumentType.RECEIPT, date, actor);
        Payment receipt = new Payment();
        receipt.setFirmId(firmId);
        receipt.setVoucherNo(voucher.number());
        receipt.setFinancialYear(voucher.financialYear());
        receipt.setPaymentDate(date);
        receipt.setKind(PaymentKind.CLIENT_RECEIPT);
        receipt.setMoneyAccountId(account.getId());
        receipt.setPartyId(client.getId());
        receipt.setAmount(amount);
        receipt.setMode(c.mode());
        receipt.setReference(reference);
        receipt.setNotes(notes);
        receipt.setCreatedBy(actor);
        receipt.setUpdatedBy(actor);
        receipt = money.savePayment(receipt);

        journal.post(firmId, date, JournalSourceType.PAYMENT, receipt.getId(),
                "Receipt " + receipt.getVoucherNo() + " from " + client.getName(), actor, List.of(
                        JournalPoster.Line.debit(account.getLedgerAccountId(), null, amount),
                        JournalPoster.Line.credit(system(firmId, JournalPoster.CLIENT_RECEIVABLE).getId(), client.getId(), amount)));

        List<Long> paidSales = new ArrayList<>();
        for (Map.Entry<ClientBills.Bill, BigDecimal> e : apply.entrySet()) {
            ClientBills.Bill bill = e.getKey();
            PaymentAllocation a = new PaymentAllocation();
            a.setFirmId(firmId);
            a.setPaymentId(receipt.getId());
            if (bill.kind() == PaymentTargetType.SALE) {
                a.setSaleId(bill.id());
                paidSales.add(bill.id());
            } else {
                a.setOpeningBalanceEntryId(bill.id());
            }
            a.setAmount(e.getValue());
            a.setAllocationDate(date);
            a.setCreatedBy(actor);
            a.setUpdatedBy(actor);
            money.saveAllocation(a);
        }
        refreshPaymentStatus(firmId, paidSales, actor);

        periods.recordedChange(firmId, date);
        audit.record(firmId, actor, ENTITY, receipt.getId(), AuditAction.CREATE, null, summary(receipt, client, apply), null);
        return views.one(firmId, receipt);
    }

    /** The user's choice: each bill must be one of this client's open bills, and not received beyond what is due. */
    private static Map<ClientBills.Bill, BigDecimal> asChosen(List<ClientBills.Bill> open, Map<UUID, BigDecimal> chosen) {
        Map<UUID, ClientBills.Bill> byId = open.stream()
                .collect(Collectors.toMap(ClientBills.Bill::publicId, Function.identity()));
        Map<ClientBills.Bill, BigDecimal> apply = new LinkedHashMap<>();
        for (Map.Entry<UUID, BigDecimal> e : chosen.entrySet()) {
            ClientBills.Bill bill = byId.get(e.getKey());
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

    /** The oldest dues first, until the receipt runs out; the rest is an advance. */
    static Map<ClientBills.Bill, BigDecimal> oldestFirst(List<ClientBills.Bill> open, BigDecimal amount) {
        Map<ClientBills.Bill, BigDecimal> apply = new LinkedHashMap<>();
        BigDecimal left = amount;
        for (ClientBills.Bill bill : open.stream().sorted(ClientBills.OLDEST_FIRST).toList()) {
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

    /** The allocations sent: each a bill once, an amount above zero, together not more than the receipt. */
    private static Map<UUID, BigDecimal> chosen(List<FieldViolation> problems, List<RecordClientReceiptCommand.Allocation> sent,
                                                BigDecimal amount) {
        Map<UUID, BigDecimal> chosen = new LinkedHashMap<>();
        Set<UUID> seen = new HashSet<>();
        BigDecimal total = BigDecimal.ZERO;
        for (int i = 0; i < sent.size(); i++) {
            RecordClientReceiptCommand.Allocation a = sent.get(i);
            String field = "allocations[" + i + "]";
            if (a == null || a.billId() == null) {
                problems.add(new FieldViolation(field + ".billId", FieldErrorCode.REQUIRED, "Choose the bill."));
                continue;
            }
            if (!seen.add(a.billId())) {
                problems.add(new FieldViolation(field + ".billId", FieldErrorCode.INVALID_FORMAT, "This bill is listed twice."));
                continue;
            }
            BigDecimal part = FarmerPaymentService.amount(problems, field + ".amount", a.amount(), "Enter the amount for this bill.");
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
    public ClientReceiptResult cancel(CancelClientReceiptCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        access.require(firmId, actor, Permission.CLIENT_RECEIPT_CANCEL);
        List<FieldViolation> problems = new ArrayList<>();
        String reason = FarmerPaymentService.text(problems, "reason", c.reason(), MAX_REASON, false);
        if (reason == null && problems.isEmpty()) {
            problems.add(new FieldViolation("reason", FieldErrorCode.REQUIRED, "Give a reason for cancelling."));
        }
        FarmerPaymentService.throwIfAny(problems);

        Payment receipt = money.lockPayment(firmId, PaymentKind.CLIENT_RECEIPT, c.receiptId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.RECEIPT_NOT_FOUND));
        if (!receipt.isActive()) {
            throw ApiException.of(MandiErrorCode.RECEIPT_CANCELLED);
        }
        periods.requireOpen(firmId, receipt.getPaymentDate());
        long receiptId = receipt.getId();
        List<PaymentAllocation> active = money.findAllocations(firmId, List.of(receiptId)).stream()
                .filter(a -> a.getStatus() == AllocationStatus.ACTIVE).toList();
        List<Long> saleIds = active.stream().map(PaymentAllocation::getSaleId).filter(Objects::nonNull).distinct().toList();
        // The bills it settled, in id order, so a receipt recorded for the client meanwhile waits.
        sales.lockAllById(firmId, saleIds);
        openings.lockAllById(firmId, active.stream().map(PaymentAllocation::getOpeningBalanceEntryId)
                .filter(Objects::nonNull).distinct().toList());

        Instant now = clock.instant();
        Map<String, Object> before = Map.of("status", "active", "amount", receipt.getAmount().toPlainString());
        journal.reverse(firmId, JournalSourceType.PAYMENT, receiptId, "Cancelled: " + reason, actor);
        receipt.cancel(actor, now, reason);
        receipt = money.savePayment(receipt);
        money.releasePaymentAllocations(firmId, receiptId, actor, now);
        refreshPaymentStatus(firmId, saleIds, actor);

        periods.recordedChange(firmId, receipt.getPaymentDate());
        audit.record(firmId, actor, ENTITY, receiptId, AuditAction.CANCEL, before, Map.of("status", "cancelled"), reason);
        Payment done = money.findPayment(firmId, PaymentKind.CLIENT_RECEIPT, c.receiptId()).orElseThrow();
        return views.one(firmId, done);
    }

    // ---- shared ----------------------------------------------------------------

    /** A sale's payment status follows what its active allocations settle. */
    private void refreshPaymentStatus(long firmId, List<Long> saleIds, Long actor) {
        if (saleIds.isEmpty()) {
            return;
        }
        Map<Long, BigDecimal> paid = sales.paidAmounts(firmId, saleIds);
        for (Sale s : sales.findAllById(firmId, saleIds)) {
            if (s.isConfirmed()) {
                s.paid(paid.getOrDefault(s.getId(), BigDecimal.ZERO));
                s.setUpdatedBy(actor);
                sales.save(s);
            }
        }
    }

    private static Map<String, Object> summary(Payment p, Party client, Map<ClientBills.Bill, BigDecimal> apply) {
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("voucherNo", p.getVoucherNo());
        s.put("date", p.getPaymentDate().toString());
        s.put("client", client.getName());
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
}
