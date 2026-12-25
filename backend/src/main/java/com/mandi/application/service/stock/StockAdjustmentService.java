package com.mandi.application.service.stock;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.CancelStockAdjustmentUseCase;
import com.mandi.application.port.in.RecordStockAdjustmentUseCase;
import com.mandi.application.port.in.dto.CancelStockAdjustmentCommand;
import com.mandi.application.port.in.dto.RecordStockAdjustmentCommand;
import com.mandi.application.port.in.dto.StockAdjustmentResult;
import com.mandi.application.port.out.CropRepositoryPort;
import com.mandi.application.port.out.CropView;
import com.mandi.application.port.out.GodownRepositoryPort;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.application.port.out.StockRecordRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.application.service.ledger.JournalPoster;
import com.mandi.application.service.period.PeriodGuard;
import com.mandi.application.service.purchase.PurchaseFields;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.firm.Godown;
import com.mandi.domain.entity.stock.StockAdjustment;
import com.mandi.domain.entity.stock.StockMovement;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.JournalSourceType;
import com.mandi.domain.enums.MovementType;
import com.mandi.domain.enums.Permission;
import com.mandi.domain.enums.StockSourceType;
import com.mandi.domain.policy.BusinessCalendar;
import com.mandi.domain.policy.StockValuation;
import com.mandi.infrastructure.config.properties.AppProperties;

/**
 * The owner's stock corrections (PRD 11.5): drying or moisture loss, damage, a count correction.
 *
 * <p><b>Recording</b>: the date is not after today and not locked; the godown is active;
 * a reason and a note are given. The holding is locked and the adjustment valued at its average cost
 * (taking out everything left takes all of its value, as for a sale); stock never goes below zero
 * (STOCK_NOT_ENOUGH). A gain posts Dr Stock / Cr Stock adjustment gain, a loss Dr Stock adjustment
 * loss / Cr Stock (source {@code STOCK_ADJUSTMENT}); an adjustment valued at zero posts nothing.
 *
 * <p><b>Cancelling</b> (with a reason, while its date is open): the movement and the
 * entry are reversed on the adjustment's date; refused if a gain's grain has since left the godown.
 */
@Service
class StockAdjustmentService implements RecordStockAdjustmentUseCase, CancelStockAdjustmentUseCase {

    static final String ENTITY = "stock_adjustment";

    private final StockRecordRepositoryPort records;
    private final GodownRepositoryPort godowns;
    private final CropRepositoryPort crops;
    private final LedgerRepositoryPort ledger;
    private final StockLedger stock;
    private final JournalPoster journal;
    private final StockViews views;
    private final FirmAccess access;
    private final PeriodGuard periods;
    private final AuditRecorder audit;
    private final AppProperties properties;
    private final Clock clock;

    StockAdjustmentService(StockRecordRepositoryPort records, GodownRepositoryPort godowns, CropRepositoryPort crops,
                           LedgerRepositoryPort ledger, StockLedger stock, JournalPoster journal, StockViews views,
                           FirmAccess access, PeriodGuard periods, AuditRecorder audit, AppProperties properties,
                           Clock clock) {
        this.records = records;
        this.godowns = godowns;
        this.crops = crops;
        this.ledger = ledger;
        this.stock = stock;
        this.journal = journal;
        this.views = views;
        this.access = access;
        this.periods = periods;
        this.audit = audit;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional
    public StockAdjustmentResult record(RecordStockAdjustmentCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        access.require(firmId, actor, Permission.STOCK_ADJUST);

        List<FieldViolation> problems = new ArrayList<>();
        LocalDate today = BusinessCalendar.today(clock.instant(), properties.businessTimeZone());
        if (c.adjustmentDate() == null) {
            problems.add(new FieldViolation("adjustmentDate", FieldErrorCode.REQUIRED, "Enter the date."));
        } else if (c.adjustmentDate().isAfter(today)) {
            problems.add(new FieldViolation("adjustmentDate", FieldErrorCode.OUT_OF_RANGE, "The date cannot be later than today."));
        }
        if (c.godownId() == null) {
            problems.add(new FieldViolation("godownId", FieldErrorCode.REQUIRED, "Choose the godown."));
        }
        if (c.cropId() == null) {
            problems.add(new FieldViolation("cropId", FieldErrorCode.REQUIRED, "Choose the crop."));
        }
        BigDecimal kg = null;
        if (c.quantityKg() == null) {
            problems.add(new FieldViolation("quantityKg", FieldErrorCode.REQUIRED, "Enter the weight to add or take off."));
        } else if (c.quantityKg().signum() == 0) {
            problems.add(new FieldViolation("quantityKg", FieldErrorCode.OUT_OF_RANGE, "Enter a weight other than zero."));
        } else {
            kg = PurchaseFields.decimal(problems, "quantityKg", c.quantityKg(), 3, PurchaseFields.MAX_WEIGHT.negate(), false,
                    PurchaseFields.MAX_WEIGHT, "This weight is too large.");
        }
        if (c.reason() == null) {
            problems.add(new FieldViolation("reason", FieldErrorCode.REQUIRED, "Choose the reason."));
        }
        String notes = PurchaseFields.text(problems, "notes", c.notes(), true);
        if (notes == null && problems.stream().noneMatch(p -> p.field().equals("notes"))) {
            problems.add(new FieldViolation("notes", FieldErrorCode.REQUIRED, "Say what happened."));
        }
        PurchaseFields.throwIfAny(problems);

        periods.requireOpen(firmId, c.adjustmentDate());
        CropView crop = crops.findForFirm(firmId, c.cropId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.CROP_NOT_FOUND));
        Godown godown = godowns.findForUpdate(firmId, c.godownId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.GODOWN_NOT_FOUND));
        if (!godown.isActive()) {
            throw ApiException.of(MandiErrorCode.GODOWN_INACTIVE);
        }
        StockLedger.Holding held = stock.lockHolding(firmId, godown.getId(), crop.cropId());
        boolean gain = kg.signum() > 0;
        BigDecimal out = kg.abs();
        if (!gain && held.quantityKg().compareTo(out) < 0) {
            throw ApiException.of(MandiErrorCode.STOCK_NOT_ENOUGH);
        }
        BigDecimal value = gain
                ? StockLedger.value(kg, held.avgCostPerKg())
                : StockValuation.outValue(out, held.quantityKg(), held.totalValue(), held.avgCostPerKg()).negate();

        StockAdjustment a = new StockAdjustment();
        a.setFirmId(firmId);
        a.setAdjustmentDate(c.adjustmentDate());
        a.setGodownId(godown.getId());
        a.setCropId(crop.cropId());
        a.setQuantityKg(kg);
        a.setCostPerKg(held.avgCostPerKg());
        a.setValue(value);
        a.setReason(c.reason());
        a.setNotes(notes);
        a.setCreatedBy(actor);
        a.setUpdatedBy(actor);
        a = records.saveAdjustment(a);

        StockMovement m = gain
                ? stock.stockIn(firmId, godown.getId(), crop.cropId(), c.adjustmentDate(), MovementType.ADJUSTMENT, kg, null,
                        held.avgCostPerKg(), value, StockSourceType.STOCK_ADJUSTMENT, a.getId(), actor)
                : stock.stockOut(firmId, godown.getId(), crop.cropId(), c.adjustmentDate(), MovementType.ADJUSTMENT, out,
                        null, StockSourceType.STOCK_ADJUSTMENT, a.getId(), actor);
        if (m.getTotalCost().compareTo(value) != 0) {
            throw new IllegalStateException("Adjustment " + a.getId() + " valued " + value + ", stock moved " + m.getTotalCost());
        }
        if (value.signum() != 0) {
            long stockAccount = system(firmId, "stock");
            BigDecimal amount = value.abs();
            journal.post(firmId, c.adjustmentDate(), JournalSourceType.STOCK_ADJUSTMENT, a.getId(),
                    "Stock adjustment, " + godown.getName() + ", " + crop.nameEn(), actor, gain
                            ? List.of(JournalPoster.Line.debit(stockAccount, null, amount),
                                    JournalPoster.Line.credit(system(firmId, "stock_adjustment_gain"), null, amount))
                            : List.of(JournalPoster.Line.debit(system(firmId, "stock_adjustment_loss"), null, amount),
                                    JournalPoster.Line.credit(stockAccount, null, amount)));
        }

        periods.recordedChange(firmId, c.adjustmentDate());
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("adjustmentDate", a.getAdjustmentDate().toString());
        summary.put("godown", godown.getName());
        summary.put("crop", crop.nameEn());
        summary.put("quantityKg", kg.toPlainString());
        summary.put("value", value.toPlainString());
        summary.put("reason", c.reason().name().toLowerCase());
        audit.record(firmId, actor, ENTITY, a.getId(), AuditAction.CREATE, null, summary, notes);
        return views.adjustment(firmId, a);
    }

    @Override
    @Transactional
    public StockAdjustmentResult cancel(CancelStockAdjustmentCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        access.require(firmId, actor, Permission.STOCK_CANCEL_ADJUSTMENT);
        String reason = StockTransferService.reason(c.reason());
        StockAdjustment a = records.lockAdjustment(firmId, c.adjustmentId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.STOCK_ADJUSTMENT_NOT_FOUND));
        if (!a.isActive()) {
            throw ApiException.of(MandiErrorCode.STOCK_ADJUSTMENT_CANCELLED);
        }
        periods.requireOpen(firmId, a.getAdjustmentDate());

        stock.reverse(firmId, StockSourceType.STOCK_ADJUSTMENT, a.getId(), actor);
        if (a.getValue().signum() != 0) {
            journal.reverse(firmId, JournalSourceType.STOCK_ADJUSTMENT, a.getId(), "Cancelled: " + reason, actor);
        }
        a.cancel(actor, clock.instant(), reason);
        a = records.saveAdjustment(a);

        periods.recordedChange(firmId, a.getAdjustmentDate());
        audit.record(firmId, actor, ENTITY, a.getId(), AuditAction.CANCEL, Map.of("status", "active"),
                Map.of("status", "cancelled"), reason);
        return views.adjustment(firmId, a);
    }

    private long system(long firmId, String key) {
        return ledger.findSystemAccount(firmId, key)
                .orElseThrow(() -> new IllegalStateException("Firm " + firmId + " has no " + key + " account"))
                .getId();
    }
}
