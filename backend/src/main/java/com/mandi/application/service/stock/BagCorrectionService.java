package com.mandi.application.service.stock;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.CancelBagCorrectionUseCase;
import com.mandi.application.port.in.RecordBagCorrectionUseCase;
import com.mandi.application.port.in.dto.BagCorrectionResult;
import com.mandi.application.port.in.dto.CancelBagCorrectionCommand;
import com.mandi.application.port.in.dto.RecordBagCorrectionCommand;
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
import com.mandi.domain.entity.stock.StockBagCorrection;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.Permission;
import com.mandi.domain.policy.BusinessCalendar;
import com.mandi.infrastructure.config.properties.AppProperties;

/**
 * Correcting how many full bags a godown holds (docs/bag-count-plan.md): bags merged, split, torn or
 * miscounted. Weight is the true stock, so the weight, value, average cost and books never change.
 *
 * <p><b>Recording</b>: always today, not on a locked date; the godown is active and holds the crop. The
 * user gives the bags counted and the count they were shown: BAG_COUNT_CHANGED if a sale, receipt or
 * transfer has changed it since. The difference is worked out from the locked balance, not from the sum of
 * the movements, because bags are optional on them.
 *
 * <p><b>Cancelling</b> (with a reason, while its date is open): the difference is taken back.
 */
@Service
class BagCorrectionService implements RecordBagCorrectionUseCase, CancelBagCorrectionUseCase {

    static final String ENTITY = "stock_bag_correction";
    static final int MAX_BAGS = 10_000_000;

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

    BagCorrectionService(StockRecordRepositoryPort records, GodownRepositoryPort godowns, CropRepositoryPort crops,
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
    public BagCorrectionResult record(RecordBagCorrectionCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        access.require(firmId, actor, Permission.STOCK_ADJUST);

        List<FieldViolation> problems = new ArrayList<>();
        if (c.godownId() == null) {
            problems.add(new FieldViolation("godownId", FieldErrorCode.REQUIRED, "Choose the godown."));
        }
        if (c.cropId() == null) {
            problems.add(new FieldViolation("cropId", FieldErrorCode.REQUIRED, "Choose the crop."));
        }
        if (c.countedBags() == null) {
            problems.add(new FieldViolation("countedBags", FieldErrorCode.REQUIRED, "Enter the bags counted."));
        } else if (c.countedBags() < 0 || c.countedBags() > MAX_BAGS) {
            problems.add(new FieldViolation("countedBags", FieldErrorCode.OUT_OF_RANGE, "Enter zero or more bags."));
        }
        if (c.expectedBags() == null) {
            problems.add(new FieldViolation("expectedBags", FieldErrorCode.REQUIRED, "Send the bag count that was shown."));
        }
        if (c.reason() == null) {
            problems.add(new FieldViolation("reason", FieldErrorCode.REQUIRED, "Choose the reason."));
        }
        String notes = PurchaseFields.text(problems, "notes", c.notes(), true);
        PurchaseFields.throwIfAny(problems);

        LocalDate today = BusinessCalendar.today(clock.instant(), properties.businessTimeZone());
        periods.requireOpen(firmId, today);
        CropView crop = crops.findForFirm(firmId, c.cropId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.CROP_NOT_FOUND));
        Godown godown = godowns.findForUpdate(firmId, c.godownId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.GODOWN_NOT_FOUND));
        if (!godown.isActive()) {
            throw ApiException.of(MandiErrorCode.GODOWN_INACTIVE);
        }
        StockLedger.Holding held = stock.lockHolding(firmId, godown.getId(), crop.cropId());
        if (held.quantityKg().signum() == 0) {
            throw ApiException.of(MandiErrorCode.BAG_CORRECTION_NO_STOCK);
        }
        if (held.bagCount() != c.expectedBags()) {
            throw ApiException.of(MandiErrorCode.BAG_COUNT_CHANGED);
        }
        if (held.bagCount() == c.countedBags()) {
            throw PurchaseFields.invalid("countedBags", FieldErrorCode.OUT_OF_RANGE, "This is already the bag count.");
        }

        StockBagCorrection b = new StockBagCorrection();
        b.setFirmId(firmId);
        b.setCorrectionDate(today);
        b.setGodownId(godown.getId());
        b.setCropId(crop.cropId());
        b.setOldCount(held.bagCount());
        b.setNewCount(c.countedBags());
        b.setReason(c.reason());
        b.setNotes(notes);
        b.setCreatedBy(actor);
        b.setUpdatedBy(actor);
        b = records.saveBagCorrection(b);
        stock.correctBags(firmId, godown.getId(), crop.cropId(), today, c.countedBags() - held.bagCount(), b.getId(), actor);

        periods.recordedChange(firmId, today);
        Map<String, Object> before = Map.of("bagCount", held.bagCount());
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("godown", godown.getName());
        after.put("crop", crop.nameEn());
        after.put("bagCount", c.countedBags());
        after.put("reason", c.reason().name().toLowerCase());
        audit.record(firmId, actor, ENTITY, b.getId(), AuditAction.CREATE, before, after, notes);
        return views.bagCorrection(firmId, b);
    }

    @Override
    @Transactional
    public BagCorrectionResult cancel(CancelBagCorrectionCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        access.require(firmId, actor, Permission.STOCK_CANCEL_ADJUSTMENT);
        String reason = StockTransferService.reason(c.reason());
        StockBagCorrection b = records.lockBagCorrection(firmId, c.correctionId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.BAG_CORRECTION_NOT_FOUND));
        if (!b.isActive()) {
            throw ApiException.of(MandiErrorCode.BAG_CORRECTION_CANCELLED);
        }
        periods.requireOpen(firmId, b.getCorrectionDate());

        stock.reverseBags(firmId, b.getId(), actor);
        b.cancel(actor, clock.instant(), reason);
        b = records.saveBagCorrection(b);

        periods.recordedChange(firmId, b.getCorrectionDate());
        audit.record(firmId, actor, ENTITY, b.getId(), AuditAction.CANCEL, Map.of("status", "active"),
                Map.of("status", "cancelled"), reason);
        return views.bagCorrection(firmId, b);
    }
}
