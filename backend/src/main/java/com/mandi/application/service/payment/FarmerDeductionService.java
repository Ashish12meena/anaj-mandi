package com.mandi.application.service.payment;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.ApproveDeductionUseCase;
import com.mandi.application.port.in.CancelDeductionUseCase;
import com.mandi.application.port.in.RejectDeductionUseCase;
import com.mandi.application.port.in.RequestDeductionUseCase;
import com.mandi.application.port.in.dto.ApproveDeductionCommand;
import com.mandi.application.port.in.dto.CancelDeductionCommand;
import com.mandi.application.port.in.dto.DeductionResult;
import com.mandi.application.port.in.dto.RejectDeductionCommand;
import com.mandi.application.port.in.dto.RequestDeductionCommand;
import com.mandi.application.port.out.DeductionRepositoryPort;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.application.port.out.PartyRepositoryPort;
import com.mandi.application.port.out.PurchaseRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.application.service.ledger.JournalPoster;
import com.mandi.application.service.period.PeriodGuard;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.ledger.JournalEntry;
import com.mandi.domain.entity.ledger.LedgerAccount;
import com.mandi.domain.entity.money.FarmerAdjustmentRequest;
import com.mandi.domain.entity.parties.Party;
import com.mandi.domain.entity.purchase.Purchase;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.JournalSourceType;
import com.mandi.domain.enums.PartyType;
import com.mandi.domain.enums.Permission;
import com.mandi.domain.policy.BusinessCalendar;
import com.mandi.infrastructure.config.properties.AppProperties;

/**
 * Additional deductions from a farmer with the owner's approval (PRD 12.4-12.6), each in one transaction.
 *
 * <p><b>Requesting</b>: the date is not after today and not locked, the farmer is active and a
 * reason is given. A deduction may name one of the farmer's confirmed purchases: it then settles part of that
 * bill and may not be more than the bill still owes. Without one it only lowers what the firm owes the farmer.
 * Nothing is posted yet.
 *
 * <p><b>Approving</b> (owner): the request is posted on its own date, or, when that date is locked, on an open
 * date the owner gives that is not before it. It posts Dr Farmer payable (the farmer) / Cr Farmer adjustments
 * recovered, and the linked purchase's payment status follows. The purchase must still be confirmed and owe at
 * least the amount. <b>Rejecting</b> (owner) posts nothing.
 *
 * <p><b>Cancelling</b> an approved one (owner, with a reason, while its effective date is open) reverses the
 * entry on that date; the record stays, marked cancelled. Locks are taken in the order request, farmer, purchase.
 */
@Service
class FarmerDeductionService implements RequestDeductionUseCase, ApproveDeductionUseCase, RejectDeductionUseCase,
        CancelDeductionUseCase {

    static final String ENTITY = "farmer_adjustment_request";
    static final String RECOVERED = "farmer_adjustments_recovered";
    private static final int MAX_TEXT = 500;

    private final DeductionRepositoryPort deductions;
    private final PartyRepositoryPort parties;
    private final PurchaseRepositoryPort purchases;
    private final LedgerRepositoryPort ledger;
    private final DeductionViews views;
    private final FirmAccess access;
    private final PeriodGuard periods;
    private final JournalPoster journal;
    private final AuditRecorder audit;
    private final AppProperties properties;
    private final Clock clock;

    FarmerDeductionService(DeductionRepositoryPort deductions, PartyRepositoryPort parties, PurchaseRepositoryPort purchases,
                           LedgerRepositoryPort ledger, DeductionViews views, FirmAccess access, PeriodGuard periods,
                           JournalPoster journal, AuditRecorder audit, AppProperties properties, Clock clock) {
        this.deductions = deductions;
        this.parties = parties;
        this.purchases = purchases;
        this.ledger = ledger;
        this.views = views;
        this.access = access;
        this.periods = periods;
        this.journal = journal;
        this.audit = audit;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional
    public DeductionResult request(RequestDeductionCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        access.require(firmId, actor, Permission.DEDUCTION_REQUEST);

        List<FieldViolation> problems = new ArrayList<>();
        LocalDate today = today();
        if (c.farmerId() == null) {
            problems.add(new FieldViolation("farmerId", FieldErrorCode.REQUIRED, "Choose the farmer."));
        }
        if (c.requestDate() == null) {
            problems.add(new FieldViolation("requestDate", FieldErrorCode.REQUIRED, "Enter the date."));
        } else if (c.requestDate().isAfter(today)) {
            problems.add(new FieldViolation("requestDate", FieldErrorCode.OUT_OF_RANGE, "The date cannot be later than today."));
        }
        BigDecimal amount = FarmerPaymentService.amount(problems, "amount", c.amount(), "Enter the amount to deduct.");
        String reason = FarmerPaymentService.text(problems, "reason", c.reason(), MAX_TEXT, false);
        if (reason == null && problems.stream().noneMatch(p -> p.field().equals("reason"))) {
            problems.add(new FieldViolation("reason", FieldErrorCode.REQUIRED, "Give the reason for the deduction."));
        }
        FarmerPaymentService.throwIfAny(problems);

        periods.requireOpen(firmId, c.requestDate());
        Party farmer = parties.find(firmId, PartyType.FARMER, c.farmerId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.PARTY_NOT_FOUND));
        if (!farmer.isActive()) {
            throw ApiException.of(MandiErrorCode.PARTY_INACTIVE);
        }
        Purchase bill = null;
        if (c.purchaseId() != null) {
            bill = purchases.find(firmId, c.purchaseId())
                    .orElseThrow(() -> ApiException.of(MandiErrorCode.PURCHASE_NOT_FOUND));
            requireRoom(firmId, bill, farmer.getId(), amount);
        }

        FarmerAdjustmentRequest r = new FarmerAdjustmentRequest();
        r.setFirmId(firmId);
        r.setFarmerId(farmer.getId());
        r.setPurchaseId(bill == null ? null : bill.getId());
        r.setRequestDate(c.requestDate());
        r.setAmount(amount);
        r.setReason(reason);
        r.setRequestedBy(actor);
        r.setRequestedAt(clock.instant());
        r.setCreatedBy(actor);
        r.setUpdatedBy(actor);
        r = deductions.save(r);

        Map<String, Object> after = new LinkedHashMap<>();
        after.put("farmer", farmer.getName());
        after.put("date", r.getRequestDate().toString());
        after.put("amount", amount.toPlainString());
        after.put("reason", reason);
        if (bill != null) {
            after.put("purchase", bill.getPurchaseNo());
        }
        after.put("status", "pending");
        audit.record(firmId, actor, ENTITY, r.getId(), AuditAction.CREATE, null, after, null);
        return views.one(firmId, r);
    }

    @Override
    @Transactional
    public DeductionResult approve(ApproveDeductionCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        access.require(firmId, actor, Permission.DEDUCTION_APPROVE);
        List<FieldViolation> problems = new ArrayList<>();
        String note = FarmerPaymentService.text(problems, "note", c.note(), MAX_TEXT, false);
        FarmerPaymentService.throwIfAny(problems);

        FarmerAdjustmentRequest r = lock(firmId, c);
        if (!r.isPending()) {
            throw ApiException.of(MandiErrorCode.DEDUCTION_NOT_PENDING);
        }
        LocalDate date = effectiveDate(r, c.effectiveDate());
        periods.requireOpen(firmId, date);

        Party farmer = lockFarmer(firmId, r.getFarmerId());
        if (!farmer.isActive()) {
            throw ApiException.of(MandiErrorCode.PARTY_INACTIVE);
        }
        if (r.getPurchaseId() != null) {
            Purchase bill = purchases.lockAllById(firmId, List.of(r.getPurchaseId())).stream().findFirst()
                    .orElseThrow(() -> ApiException.of(MandiErrorCode.DEDUCTION_PURCHASE_NOT_OPEN));
            requireRoom(firmId, bill, farmer.getId(), r.getAmount());
        }

        JournalEntry entry = journal.post(firmId, date, JournalSourceType.FARMER_ADJUSTMENT_REQUEST, r.getId(),
                "Deduction from " + farmer.getName() + ": " + r.getReason(), actor, List.of(
                        JournalPoster.Line.debit(system(firmId, JournalPoster.FARMER_PAYABLE).getId(), farmer.getId(),
                                r.getAmount()),
                        JournalPoster.Line.credit(system(firmId, RECOVERED).getId(), null, r.getAmount())));
        r.approve(actor, clock.instant(), date, entry.getId(), note);
        r = deductions.save(r);
        if (r.getPurchaseId() != null) {
            FarmerPaymentService.refreshPaymentStatus(purchases, firmId, List.of(r.getPurchaseId()), actor);
        }

        periods.recordedChange(firmId, date);
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("status", "approved");
        after.put("effectiveDate", date.toString());
        after.put("amount", r.getAmount().toPlainString());
        if (note != null) {
            after.put("note", note);
        }
        audit.record(firmId, actor, ENTITY, r.getId(), AuditAction.APPROVE, Map.of("status", "pending"), after, note);
        return views.one(firmId, r);
    }

    @Override
    @Transactional
    public DeductionResult reject(RejectDeductionCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        access.require(firmId, actor, Permission.DEDUCTION_APPROVE);
        List<FieldViolation> problems = new ArrayList<>();
        String note = FarmerPaymentService.text(problems, "note", c.note(), MAX_TEXT, false);
        FarmerPaymentService.throwIfAny(problems);

        FarmerAdjustmentRequest r = deductions.lock(firmId, c.deductionId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.DEDUCTION_NOT_FOUND));
        if (!r.isPending()) {
            throw ApiException.of(MandiErrorCode.DEDUCTION_NOT_PENDING);
        }
        r.reject(actor, clock.instant(), note);
        r = deductions.save(r);
        audit.record(firmId, actor, ENTITY, r.getId(), AuditAction.REJECT, Map.of("status", "pending"),
                Map.of("status", "rejected"), note);
        return views.one(firmId, r);
    }

    @Override
    @Transactional
    public DeductionResult cancel(CancelDeductionCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        access.require(firmId, actor, Permission.DEDUCTION_CANCEL);
        String reason = OwnerMoneyService.reason(c.reason());

        FarmerAdjustmentRequest r = deductions.lock(firmId, c.deductionId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.DEDUCTION_NOT_FOUND));
        if (!r.isApproved()) {
            throw ApiException.of(MandiErrorCode.DEDUCTION_NOT_APPROVED);
        }
        periods.requireOpen(firmId, r.getEffectiveDate());
        if (r.getPurchaseId() != null) {
            purchases.lockAllById(firmId, List.of(r.getPurchaseId()));
        }
        journal.reverse(firmId, JournalSourceType.FARMER_ADJUSTMENT_REQUEST, r.getId(), "Cancelled: " + reason, actor);
        r.cancel(actor, clock.instant(), reason);
        r = deductions.save(r);
        if (r.getPurchaseId() != null) {
            FarmerPaymentService.refreshPaymentStatus(purchases, firmId, List.of(r.getPurchaseId()), actor);
        }

        periods.recordedChange(firmId, r.getEffectiveDate());
        audit.record(firmId, actor, ENTITY, r.getId(), AuditAction.CANCEL,
                Map.of("status", "approved", "amount", r.getAmount().toPlainString()), Map.of("status", "cancelled"), reason);
        return views.one(firmId, r);
    }

    // ---- shared ----------------------------------------------------------------

    private FarmerAdjustmentRequest lock(long firmId, ApproveDeductionCommand c) {
        return deductions.lock(firmId, c.deductionId()).orElseThrow(() -> ApiException.of(MandiErrorCode.DEDUCTION_NOT_FOUND));
    }

    /**
     * The request date when none is given; otherwise the given date, which may not be after today or before
     * the request date. Whether it is open is checked next.
     */
    private LocalDate effectiveDate(FarmerAdjustmentRequest r, LocalDate given) {
        if (given == null) {
            return r.getRequestDate();
        }
        List<FieldViolation> problems = new ArrayList<>();
        if (given.isAfter(today())) {
            problems.add(new FieldViolation("effectiveDate", FieldErrorCode.OUT_OF_RANGE, "The date cannot be later than today."));
        } else if (given.isBefore(r.getRequestDate())) {
            problems.add(new FieldViolation("effectiveDate", FieldErrorCode.OUT_OF_RANGE,
                    "The date cannot be before the request date."));
        }
        FarmerPaymentService.throwIfAny(problems);
        return given;
    }

    /** The purchase is this farmer's, confirmed, and still owes at least {@code amount}. */
    private void requireRoom(long firmId, Purchase bill, long farmerId, BigDecimal amount) {
        if (!bill.isConfirmed() || !bill.getFarmerId().equals(farmerId)) {
            throw ApiException.of(MandiErrorCode.DEDUCTION_PURCHASE_NOT_OPEN);
        }
        BigDecimal settled = purchases.settledAmounts(firmId, List.of(bill.getId())).getOrDefault(bill.getId(), BigDecimal.ZERO);
        if (amount.compareTo(bill.getNetPayable().subtract(settled)) > 0) {
            throw ApiException.of(MandiErrorCode.DEDUCTION_MORE_THAN_DUE);
        }
    }

    private Party lockFarmer(long firmId, long farmerId) {
        Party found = parties.findAllById(firmId, List.of(farmerId)).stream().findFirst()
                .orElseThrow(() -> new IllegalStateException("Deduction farmer " + farmerId + " is missing"));
        return parties.findForUpdate(firmId, PartyType.FARMER, found.getPublicId())
                .orElseThrow(() -> new IllegalStateException("Deduction farmer " + farmerId + " is missing"));
    }

    private LocalDate today() {
        return BusinessCalendar.today(clock.instant(), properties.businessTimeZone());
    }

    private LedgerAccount system(long firmId, String key) {
        return ledger.findSystemAccount(firmId, key)
                .orElseThrow(() -> new IllegalStateException("Firm " + firmId + " has no " + key + " account"));
    }
}
