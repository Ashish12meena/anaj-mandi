package com.mandi.application.service.stock;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.CancelStockTransferUseCase;
import com.mandi.application.port.in.RecordStockTransferUseCase;
import com.mandi.application.port.in.dto.CancelStockTransferCommand;
import com.mandi.application.port.in.dto.RecordStockTransferCommand;
import com.mandi.application.port.in.dto.StockTransferResult;
import com.mandi.application.port.out.CropRepositoryPort;
import com.mandi.application.port.out.CropView;
import com.mandi.application.port.out.GodownRepositoryPort;
import com.mandi.application.port.out.StockRecordRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.application.service.period.PeriodGuard;
import com.mandi.application.service.purchase.PurchaseFields;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.firm.Godown;
import com.mandi.domain.entity.stock.StockMovement;
import com.mandi.domain.entity.stock.StockTransfer;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.MovementType;
import com.mandi.domain.enums.Permission;
import com.mandi.domain.enums.StockSourceType;
import com.mandi.domain.policy.BusinessCalendar;
import com.mandi.infrastructure.config.properties.AppProperties;

/**
 * Moving a crop between two of the firm's godowns (PRD 11.4) and cancelling a move (PRD 20.3).
 *
 * <p><b>Recording</b> (owner or staff): the date is not after today and not locked; both godowns are
 * the firm's and active, and not the same. Both godown rows, then both holdings, are locked in godown
 * order, so two transfers between the same godowns never wait on each other. The source must hold
 * the quantity (STOCK_NOT_ENOUGH). The grain leaves at the source's average cost and arrives at the
 * same value, so the firm's stock value does not change and nothing is posted to the books.
 *
 * <p><b>Cancelling</b> (with a reason, while its date is open): both movements are
 * reversed on the transfer's date; refused if the receiving godown no longer holds the grain.
 */
@Service
class StockTransferService implements RecordStockTransferUseCase, CancelStockTransferUseCase {

    static final String ENTITY = "stock_transfer";

    private final StockRecordRepositoryPort records;
    private final GodownRepositoryPort godowns;
    private final CropRepositoryPort crops;
    private final StockLedger stock;
    private final StockViews views;
    private final FirmAccess access;
    private final PeriodGuard periods;
    private final AuditRecorder audit;
    private final AppProperties properties;
    private final Clock clock;

    StockTransferService(StockRecordRepositoryPort records, GodownRepositoryPort godowns, CropRepositoryPort crops,
                         StockLedger stock, StockViews views, FirmAccess access, PeriodGuard periods,
                         AuditRecorder audit, AppProperties properties, Clock clock) {
        this.records = records;
        this.godowns = godowns;
        this.crops = crops;
        this.stock = stock;
        this.views = views;
        this.access = access;
        this.periods = periods;
        this.audit = audit;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional
    public StockTransferResult record(RecordStockTransferCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        access.require(firmId, actor, Permission.STOCK_TRANSFER);

        List<FieldViolation> problems = new ArrayList<>();
        LocalDate today = BusinessCalendar.today(clock.instant(), properties.businessTimeZone());
        if (c.transferDate() == null) {
            problems.add(new FieldViolation("transferDate", FieldErrorCode.REQUIRED, "Enter the date."));
        } else if (c.transferDate().isAfter(today)) {
            problems.add(new FieldViolation("transferDate", FieldErrorCode.OUT_OF_RANGE, "The date cannot be later than today."));
        }
        if (c.cropId() == null) {
            problems.add(new FieldViolation("cropId", FieldErrorCode.REQUIRED, "Choose the crop."));
        }
        if (c.fromGodownId() == null) {
            problems.add(new FieldViolation("fromGodownId", FieldErrorCode.REQUIRED, "Choose the godown it leaves."));
        }
        if (c.toGodownId() == null) {
            problems.add(new FieldViolation("toGodownId", FieldErrorCode.REQUIRED, "Choose the godown it goes to."));
        } else if (c.toGodownId().equals(c.fromGodownId())) {
            problems.add(new FieldViolation("toGodownId", FieldErrorCode.OUT_OF_RANGE, "Choose a different godown."));
        }
        BigDecimal kg = quantity(problems, c.quantityKg());
        Integer bags = PurchaseFields.whole(problems, "bagCount", c.bagCount(), 0, "Enter zero or more bags.");
        String notes = PurchaseFields.text(problems, "notes", c.notes(), true);
        PurchaseFields.throwIfAny(problems);

        periods.requireOpen(firmId, c.transferDate());
        CropView crop = crops.findForFirm(firmId, c.cropId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.CROP_NOT_FOUND));
        // Both godown rows, locked in a fixed order (deactivating either waits; two moves between the
        // same godowns take turns), then both holdings in godown order.
        Godown from = null;
        Godown to = null;
        for (UUID id : List.of(c.fromGodownId(), c.toGodownId()).stream().sorted().toList()) {
            Godown g = godowns.findForUpdate(firmId, id).orElseThrow(() -> ApiException.of(MandiErrorCode.GODOWN_NOT_FOUND));
            if (!g.isActive()) {
                throw ApiException.of(MandiErrorCode.GODOWN_INACTIVE);
            }
            if (id.equals(c.fromGodownId())) {
                from = g;
            } else {
                to = g;
            }
        }
        StockLedger.Holding source = null;
        for (Godown g : List.of(from, to).stream().sorted(Comparator.comparing(Godown::getId)).toList()) {
            StockLedger.Holding h = stock.lockHolding(firmId, g.getId(), crop.cropId());
            if (g == from) {
                source = h;
            }
        }
        if (source.quantityKg().compareTo(kg) < 0) {
            throw ApiException.of(MandiErrorCode.STOCK_NOT_ENOUGH);
        }

        StockTransfer t = new StockTransfer();
        t.setFirmId(firmId);
        t.setTransferDate(c.transferDate());
        t.setCropId(crop.cropId());
        t.setFromGodownId(from.getId());
        t.setToGodownId(to.getId());
        t.setQuantityKg(kg);
        t.setBagCount(bags);
        t.setCostPerKg(source.avgCostPerKg());
        t.setNotes(notes);
        t.setCreatedBy(actor);
        t.setUpdatedBy(actor);
        t = records.saveTransfer(t);

        StockMovement out = stock.stockOut(firmId, from.getId(), crop.cropId(), c.transferDate(), MovementType.TRANSFER_OUT,
                kg, bags, StockSourceType.STOCK_TRANSFER, t.getId(), actor);
        stock.stockIn(firmId, to.getId(), crop.cropId(), c.transferDate(), MovementType.TRANSFER_IN, kg, bags,
                out.getCostPerKg(), out.getTotalCost().negate(), StockSourceType.STOCK_TRANSFER, t.getId(), actor);

        periods.recordedChange(firmId, c.transferDate());
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("transferDate", t.getTransferDate().toString());
        summary.put("crop", crop.nameEn());
        summary.put("from", from.getName());
        summary.put("to", to.getName());
        summary.put("quantityKg", kg.toPlainString());
        summary.put("value", out.getTotalCost().negate().toPlainString());
        audit.record(firmId, actor, ENTITY, t.getId(), AuditAction.CREATE, null, summary, null);
        return views.transfer(firmId, t);
    }

    @Override
    @Transactional
    public StockTransferResult cancel(CancelStockTransferCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        access.require(firmId, actor, Permission.STOCK_CANCEL_TRANSFER);
        String reason = reason(c.reason());
        StockTransfer t = records.lockTransfer(firmId, c.transferId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.STOCK_TRANSFER_NOT_FOUND));
        if (!t.isActive()) {
            throw ApiException.of(MandiErrorCode.STOCK_TRANSFER_CANCELLED);
        }
        periods.requireOpen(firmId, t.getTransferDate());

        stock.reverseAll(firmId, StockSourceType.STOCK_TRANSFER, t.getId(), actor);
        t.cancel(actor, clock.instant(), reason);
        t = records.saveTransfer(t);

        periods.recordedChange(firmId, t.getTransferDate());
        audit.record(firmId, actor, ENTITY, t.getId(), AuditAction.CANCEL, Map.of("status", "active"),
                Map.of("status", "cancelled"), reason);
        return views.transfer(firmId, t);
    }

    static BigDecimal quantity(List<FieldViolation> problems, BigDecimal value) {
        if (value == null) {
            problems.add(new FieldViolation("quantityKg", FieldErrorCode.REQUIRED, "Enter the weight."));
            return null;
        }
        return PurchaseFields.decimal(problems, "quantityKg", value, 3, BigDecimal.ZERO, true, PurchaseFields.MAX_WEIGHT,
                "Enter a weight above zero.");
    }

    static String reason(String value) {
        String reason = PurchaseFields.tidy(value);
        if (reason == null) {
            throw PurchaseFields.invalid("reason", FieldErrorCode.REQUIRED, "Give a reason for cancelling.");
        }
        if (reason.length() > PurchaseFields.MAX_TEXT) {
            throw PurchaseFields.invalid("reason", FieldErrorCode.TOO_LONG, "The reason is too long.");
        }
        return reason;
    }
}
