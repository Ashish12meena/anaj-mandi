package com.mandi.application.service.purchase;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.CancelStockReceiptUseCase;
import com.mandi.application.port.in.ReceivePurchaseStockUseCase;
import com.mandi.application.port.in.dto.CancelStockReceiptCommand;
import com.mandi.application.port.in.dto.PurchaseResult;
import com.mandi.application.port.in.dto.ReceiveStockCommand;
import com.mandi.application.port.out.GodownRepositoryPort;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.application.port.out.PurchaseRepositoryPort;
import com.mandi.application.port.out.StockRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.application.service.ledger.JournalPoster;
import com.mandi.application.service.period.PeriodGuard;
import com.mandi.application.service.stock.StockLedger;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.firm.Godown;
import com.mandi.domain.entity.purchase.Purchase;
import com.mandi.domain.entity.purchase.StockReceipt;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.JournalSourceType;
import com.mandi.domain.enums.MovementType;
import com.mandi.domain.enums.Permission;
import com.mandi.domain.enums.RecordStatus;
import com.mandi.domain.enums.StockSourceType;
import com.mandi.domain.policy.BusinessCalendar;
import com.mandi.infrastructure.config.properties.AppProperties;

/**
 * Receiving a confirmed purchase's grain later, in full or in parts (PRD 11.2, Data Model 7.3), and
 * cancelling one receipt (PRD 20.3). Each action needs its permission.
 *
 * <p>A receipt is valued at the purchase's cost: received kg x cost per kg, to the paisa. The receipt
 * that completes the purchase takes what is left of the gross amount instead, so Stock in transit
 * for the purchase comes to exactly zero (Data Model 8.3: Dr Stock / Cr Stock in transit).
 */
@Service
class PurchaseReceiptService implements ReceivePurchaseStockUseCase, CancelStockReceiptUseCase {

    static final String ENTITY = "stock_receipt";

    private final PurchaseRepositoryPort purchases;
    private final GodownRepositoryPort godowns;
    private final LedgerRepositoryPort ledger;
    private final StockRepositoryPort stockMovements;
    private final FirmAccess access;
    private final PeriodGuard periods;
    private final JournalPoster journal;
    private final StockLedger stock;
    private final AuditRecorder audit;
    private final PurchaseViews views;
    private final AppProperties properties;
    private final Clock clock;

    PurchaseReceiptService(PurchaseRepositoryPort purchases, GodownRepositoryPort godowns, LedgerRepositoryPort ledger,
                           StockRepositoryPort stockMovements, FirmAccess access, PeriodGuard periods,
                           JournalPoster journal, StockLedger stock, AuditRecorder audit, PurchaseViews views,
                           AppProperties properties, Clock clock) {
        this.purchases = purchases;
        this.godowns = godowns;
        this.ledger = ledger;
        this.stockMovements = stockMovements;
        this.access = access;
        this.periods = periods;
        this.journal = journal;
        this.stock = stock;
        this.audit = audit;
        this.views = views;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional
    public PurchaseResult receive(ReceiveStockCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        FirmAccess.Member member = access.require(firmId, actor, Permission.STOCK_RECEIPT_RECEIVE);

        List<FieldViolation> problems = new ArrayList<>();
        LocalDate today = BusinessCalendar.today(clock.instant(), properties.businessTimeZone());
        if (c.receiptDate() == null) {
            problems.add(new FieldViolation("receiptDate", FieldErrorCode.REQUIRED, "Enter the date the grain arrived."));
        } else if (c.receiptDate().isAfter(today)) {
            problems.add(new FieldViolation("receiptDate", FieldErrorCode.OUT_OF_RANGE, "The date cannot be later than today."));
        }
        if (c.godownId() == null) {
            problems.add(new FieldViolation("godownId", FieldErrorCode.REQUIRED, "Choose the godown."));
        }
        BigDecimal kg = c.quantityKg() == null ? null : PurchaseFields.decimal(problems, "quantityKg", c.quantityKg(), 3,
                BigDecimal.ZERO, true, PurchaseFields.MAX_WEIGHT, "Enter a weight above zero.");
        if (c.quantityKg() == null) {
            problems.add(new FieldViolation("quantityKg", FieldErrorCode.REQUIRED, "Enter the weight received."));
        }
        Integer bags = PurchaseFields.whole(problems, "bagCount", c.bagCount(), 0, "Enter zero or more bags.");
        String notes = PurchaseFields.text(problems, "notes", c.notes(), true);
        PurchaseFields.throwIfAny(problems);

        Purchase p = purchases.findForUpdate(firmId, c.purchaseId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.PURCHASE_NOT_FOUND));
        if (!p.isConfirmed()) {
            throw ApiException.of(MandiErrorCode.PURCHASE_NOT_CONFIRMED);
        }
        if (c.receiptDate().isBefore(p.getPurchaseDate())) {
            throw PurchaseFields.invalid("receiptDate", FieldErrorCode.OUT_OF_RANGE,
                    "The grain cannot arrive before the purchase date.");
        }
        periods.requireOpen(firmId, c.receiptDate());
        Godown godown = godowns.findForUpdate(firmId, c.godownId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.GODOWN_NOT_FOUND));
        if (!godown.isActive()) {
            throw ApiException.of(MandiErrorCode.GODOWN_INACTIVE);
        }

        List<StockReceipt> active = activeReceipts(firmId, p);
        BigDecimal receivedKg = active.stream().map(StockReceipt::getQuantityKg).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal pendingKg = p.getNetWeightKg().subtract(receivedKg);
        int compared = kg.compareTo(pendingKg);
        if (compared > 0) {
            throw ApiException.of(MandiErrorCode.RECEIPT_MORE_THAN_PENDING);
        }
        BigDecimal value;
        if (compared == 0) {
            // The last part takes what is left, so the purchase's value in transit clears exactly.
            BigDecimal booked = active.stream()
                    .map(r -> stockMovements.findMovement(firmId, StockSourceType.STOCK_RECEIPT, r.getId())
                            .orElseThrow(() -> new IllegalStateException("Receipt " + r.getId() + " has no stock movement"))
                            .getTotalCost())
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            value = p.getGrossAmount().subtract(booked);
        } else {
            value = StockLedger.value(kg, p.getCostPerKg());
        }
        if (value.signum() < 0) {
            value = BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);
        }

        StockReceipt r = new StockReceipt();
        r.setFirmId(firmId);
        r.setPurchaseId(p.getId());
        r.setGodownId(godown.getId());
        r.setReceiptDate(c.receiptDate());
        r.setQuantityKg(kg);
        r.setBagCount(bags);
        r.setNotes(notes);
        r.setCreatedBy(actor);
        r.setUpdatedBy(actor);
        r = purchases.saveReceipt(r);

        if (value.signum() > 0) {
            journal.post(firmId, c.receiptDate(), JournalSourceType.STOCK_RECEIPT, r.getId(),
                    "Stock received, purchase " + p.getPurchaseNo(), actor, List.of(
                            JournalPoster.Line.debit(ledger.findSystemAccount(firmId, "stock").orElseThrow().getId(), null, value),
                            JournalPoster.Line.credit(ledger.findSystemAccount(firmId, "stock_in_transit").orElseThrow().getId(),
                                    null, value)));
        }
        stock.stockIn(firmId, godown.getId(), p.getCropId(), c.receiptDate(), MovementType.PURCHASE_RECEIPT, kg, bags,
                p.getCostPerKg(), value, StockSourceType.STOCK_RECEIPT, r.getId(), actor);
        p.received(receivedKg.add(kg));
        p.setUpdatedBy(actor);
        purchases.save(p);

        periods.recordedChange(firmId, c.receiptDate());
        audit.record(firmId, actor, ENTITY, r.getId(), AuditAction.CREATE, null, summary(r, p, godown), null);
        Purchase done = purchases.find(firmId, c.purchaseId()).orElseThrow();
        return views.detail(done, member, actor);
    }

    @Override
    @Transactional
    public PurchaseResult cancel(CancelStockReceiptCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        FirmAccess.Member member = access.require(firmId, actor, Permission.STOCK_RECEIPT_CANCEL);
        String reason = PurchaseFields.tidy(c.reason());
        if (reason == null) {
            throw PurchaseFields.invalid("reason", FieldErrorCode.REQUIRED, "Give a reason for cancelling.");
        }
        if (reason.length() > PurchaseFields.MAX_TEXT) {
            throw PurchaseFields.invalid("reason", FieldErrorCode.TOO_LONG, "The reason is too long.");
        }
        Purchase p = purchases.findForUpdate(firmId, c.purchaseId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.PURCHASE_NOT_FOUND));
        StockReceipt r = purchases.findReceipts(firmId, p.getId()).stream()
                .filter(x -> x.getPublicId().equals(c.receiptId())).findFirst()
                .orElseThrow(() -> ApiException.of(MandiErrorCode.STOCK_RECEIPT_NOT_FOUND));
        if (r.getStatus() != RecordStatus.ACTIVE) {
            throw ApiException.of(MandiErrorCode.STOCK_RECEIPT_CANCELLED);
        }
        if (!p.isConfirmed()) {
            throw ApiException.of(MandiErrorCode.PURCHASE_NOT_CONFIRMED);
        }
        periods.requireOpen(firmId, r.getReceiptDate());

        String narration = "Cancelled: " + reason;
        long receiptId = r.getId();
        // A receipt valued at zero (rounding left nothing of the gross) posted no entry.
        boolean posted = stockMovements.findMovement(firmId, StockSourceType.STOCK_RECEIPT, receiptId)
                .map(m -> m.getTotalCost().signum() > 0).orElse(false);
        stock.reverse(firmId, StockSourceType.STOCK_RECEIPT, receiptId, actor);
        if (posted) {
            journal.reverse(firmId, JournalSourceType.STOCK_RECEIPT, receiptId, narration, actor);
        }
        Instant now = clock.instant();
        r.setStatus(RecordStatus.CANCELLED);
        r.setCancelledBy(actor);
        r.setCancelledAt(now);
        r.setCancelReason(reason);
        r.setUpdatedBy(actor);
        purchases.saveReceipt(r);

        BigDecimal receivedKg = activeReceipts(firmId, p).stream()
                .map(StockReceipt::getQuantityKg).reduce(BigDecimal.ZERO, BigDecimal::add);
        p.received(receivedKg);
        p.setUpdatedBy(actor);
        purchases.save(p);

        periods.recordedChange(firmId, r.getReceiptDate());
        audit.record(firmId, actor, ENTITY, r.getId(), AuditAction.CANCEL, Map.of("status", "active"),
                Map.of("status", "cancelled"), reason);
        Purchase done = purchases.find(firmId, c.purchaseId()).orElseThrow();
        return views.detail(done, member, actor);
    }

    private List<StockReceipt> activeReceipts(long firmId, Purchase p) {
        return purchases.findReceipts(firmId, p.getId()).stream().filter(x -> x.getStatus() == RecordStatus.ACTIVE).toList();
    }

    private static Map<String, Object> summary(StockReceipt r, Purchase p, Godown g) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("purchaseNo", p.getPurchaseNo());
        m.put("receiptDate", r.getReceiptDate().toString());
        m.put("godown", g.getName());
        m.put("quantityKg", r.getQuantityKg().toPlainString());
        if (r.getBagCount() != null) {
            m.put("bagCount", r.getBagCount());
        }
        return m;
    }
}
