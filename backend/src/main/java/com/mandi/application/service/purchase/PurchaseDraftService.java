package com.mandi.application.service.purchase;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.CreatePurchaseDraftUseCase;
import com.mandi.application.port.in.DeletePurchaseDraftUseCase;
import com.mandi.application.port.in.UpdatePurchaseDraftUseCase;
import com.mandi.application.port.in.dto.PurchaseRefCommand;
import com.mandi.application.port.in.dto.PurchaseResult;
import com.mandi.application.port.in.dto.SavePurchaseCommand;
import com.mandi.application.port.out.CropRepositoryPort;
import com.mandi.application.port.out.CropView;
import com.mandi.application.port.out.GodownRepositoryPort;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.application.port.out.PartyRepositoryPort;
import com.mandi.application.port.out.PurchaseRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.application.service.firm.MandiSettingsAccess;
import com.mandi.application.service.period.PeriodGuard;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.calculation.PurchaseCalculation;
import com.mandi.domain.calculation.PurchaseSettings;
import com.mandi.domain.entity.firm.Godown;
import com.mandi.domain.entity.ledger.ExpenseCategory;
import com.mandi.domain.entity.parties.Party;
import com.mandi.domain.entity.purchase.Purchase;
import com.mandi.domain.entity.settings.FirmMandi;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.BagWeightSource;
import com.mandi.domain.enums.ChargeTreatment;
import com.mandi.domain.enums.PartyType;
import com.mandi.domain.enums.Permission;
import com.mandi.domain.enums.RateUnit;
import com.mandi.domain.enums.WeightInputMode;

/**
 * Purchase drafts (PRD 9.2, 20.2): save, change and delete. A draft has no number and changes
 * no balance or stock. Saving one needs PURCHASE_DRAFT; someone else's draft is changed or
 * deleted only with PURCHASE_EDIT_OTHERS_DRAFTS (DRAFT_NOT_YOURS). Every save works the preview out again with the rules in force on
 * its date and keeps it, so the register shows the draft's figures.
 *
 * <p>A draft may be incomplete, but what it has must be well formed (VALIDATION_FAILED), point at
 * the firm's own mandi, farmer, crop and godown, and be dated after the lock date (DATE_LOCKED).
 */
@Service
class PurchaseDraftService implements CreatePurchaseDraftUseCase, UpdatePurchaseDraftUseCase, DeletePurchaseDraftUseCase {

    static final String ENTITY = "purchase";
    private static final int MAX_ONE_OFFS = 20;

    private final PurchaseRepositoryPort purchases;
    private final PartyRepositoryPort parties;
    private final CropRepositoryPort crops;
    private final GodownRepositoryPort godowns;
    private final LedgerRepositoryPort ledger;
    private final FirmAccess access;
    private final MandiSettingsAccess mandiAccess;
    private final PeriodGuard periods;
    private final AuditRecorder audit;
    private final PurchaseCalculations calculations;
    private final PurchaseViews views;

    PurchaseDraftService(PurchaseRepositoryPort purchases, PartyRepositoryPort parties, CropRepositoryPort crops,
                         GodownRepositoryPort godowns, LedgerRepositoryPort ledger, FirmAccess access,
                         MandiSettingsAccess mandiAccess, PeriodGuard periods, AuditRecorder audit,
                         PurchaseCalculations calculations, PurchaseViews views) {
        this.purchases = purchases;
        this.parties = parties;
        this.crops = crops;
        this.godowns = godowns;
        this.ledger = ledger;
        this.access = access;
        this.mandiAccess = mandiAccess;
        this.periods = periods;
        this.audit = audit;
        this.calculations = calculations;
        this.views = views;
    }

    @Override
    @Transactional
    public PurchaseResult create(SavePurchaseCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        FirmAccess.Member member = access.require(firmId, actor, Permission.PURCHASE_DRAFT);
        Purchase p = new Purchase();
        p.setFirmId(firmId);
        p.setCreatedBy(actor);
        fill(p, c, member);
        p = purchases.save(p);
        audit.record(firmId, actor, ENTITY, p.getId(), AuditAction.CREATE, null, summary(p), null);
        return views.detail(p, member, actor);
    }

    @Override
    @Transactional
    public PurchaseResult update(SavePurchaseCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        FirmAccess.Member member = access.requireAny(firmId, actor,
                Permission.PURCHASE_DRAFT, Permission.PURCHASE_EDIT_OTHERS_DRAFTS);
        Purchase p = editableDraft(firmId, c.purchaseId(), member, actor);
        Map<String, Object> before = summary(p);
        fill(p, c, member);
        p = purchases.save(p);
        audit.record(firmId, actor, ENTITY, p.getId(), AuditAction.UPDATE, before, summary(p), null);
        return views.detail(p, member, actor);
    }

    @Override
    @Transactional
    public void delete(PurchaseRefCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        FirmAccess.Member member = access.requireAny(firmId, actor,
                Permission.PURCHASE_DRAFT, Permission.PURCHASE_EDIT_OTHERS_DRAFTS);
        Purchase p = editableDraft(firmId, c.purchaseId(), member, actor);
        Map<String, Object> before = summary(p);
        long id = p.getId();
        purchases.delete(p);
        audit.record(firmId, actor, ENTITY, id, AuditAction.DELETE, before, null, null);
    }

    /** The draft, locked; PURCHASE_NOT_DRAFT once confirmed, DRAFT_NOT_YOURS for someone else's (staff). */
    private Purchase editableDraft(Long firmId, UUID purchaseId, FirmAccess.Member member, Long actor) {
        Purchase p = purchases.findForUpdate(firmId, purchaseId)
                .orElseThrow(() -> ApiException.of(MandiErrorCode.PURCHASE_NOT_FOUND));
        if (!p.isDraft()) {
            throw ApiException.of(MandiErrorCode.PURCHASE_NOT_DRAFT);
        }
        if (!PurchaseViews.editable(p, member, actor)) {
            throw ApiException.of(MandiErrorCode.DRAFT_NOT_YOURS);
        }
        return p;
    }

    // ---- filling a draft -------------------------------------------------------

    private void fill(Purchase p, SavePurchaseCommand c, FirmAccess.Member member) {
        long firmId = c.firmId();
        List<FieldViolation> problems = new ArrayList<>();
        if (c.purchaseDate() == null) {
            problems.add(new FieldViolation("purchaseDate", FieldErrorCode.REQUIRED, "Choose the date."));
        }
        if (c.mandiId() == null) {
            problems.add(new FieldViolation("mandiId", FieldErrorCode.REQUIRED, "Choose the mandi."));
        }
        WeightInputMode mode = Objects.requireNonNullElse(c.weightMode(), WeightInputMode.BAGS);
        RateUnit rateUnit = Objects.requireNonNullElse(c.rateUnit(), RateUnit.PER_QUINTAL);
        if (rateUnit == RateUnit.PER_BAG) {
            problems.add(new FieldViolation("rateUnit", FieldErrorCode.INVALID_VALUE, "Rate per bag is not supported yet."));
        }
        Integer bagCount = PurchaseFields.whole(problems, "bagCount", c.bagCount(), 0, "Bags cannot be less than zero.");
        BigDecimal bagWeight = PurchaseFields.decimal(problems, "bagWeightKg", c.bagWeightKg(), 3, BigDecimal.ZERO, true,
                PurchaseFields.MAX_WEIGHT, "Enter a bag weight above zero.");
        BigDecimal extra = PurchaseFields.decimal(problems, "extraWeightKg", c.extraWeightKg(), 3, BigDecimal.ZERO, false,
                PurchaseFields.MAX_WEIGHT, "Extra weight cannot be less than zero.");
        BigDecimal actual = PurchaseFields.decimal(problems, "actualWeightKg", c.actualWeightKg(), 3, BigDecimal.ZERO, true,
                PurchaseFields.MAX_WEIGHT, "Enter a weight above zero.");
        BigDecimal rate = PurchaseFields.decimal(problems, "rate", c.rate(), 4, BigDecimal.ZERO, false,
                PurchaseFields.MAX_RATE, "The rate cannot be less than zero.");
        Integer vehicles = PurchaseFields.whole(problems, "vehicleCount", c.vehicleCount(), 1, "At least one vehicle.");
        BigDecimal moisture = PurchaseFields.decimal(problems, "moisturePercent", c.moisturePercent(), 4, BigDecimal.ZERO,
                false, BigDecimal.valueOf(100), "Enter a percentage from 0 to 100.");
        String variety = PurchaseFields.text(problems, "variety", c.variety(), false);
        String quality = PurchaseFields.text(problems, "qualityNote", c.qualityNote(), false);
        String lotRef = PurchaseFields.text(problems, "lotRef", c.lotRef(), false);
        String vehicleNo = PurchaseFields.text(problems, "vehicleNo", c.vehicleNo(), false);
        String weighmentRef = PurchaseFields.text(problems, "weighmentRef", c.weighmentRef(), false);
        String notes = PurchaseFields.text(problems, "notes", c.notes(), true);
        PurchaseCalculations.Choices choices = choices(problems, c);
        PurchaseFields.throwIfAny(problems);
        if (!member.can(Permission.PURCHASE_OVERRIDE_CHARGE)
                && ChargeChanges.any(calculations.choices(p).lines(), choices.lines(), choices.oneOffs())) {
            throw FirmAccess.refused(Permission.PURCHASE_OVERRIDE_CHARGE);
        }

        periods.requireOpen(firmId, c.purchaseDate());
        FirmMandi firmMandi = mandiAccess.firmMandi(firmId, c.mandiId());
        Party farmer = c.farmerId() == null ? null : parties.find(firmId, PartyType.FARMER, c.farmerId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.PARTY_NOT_FOUND));
        CropView crop = c.cropId() == null ? null : crops.findForFirm(firmId, c.cropId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.CROP_NOT_FOUND));
        Godown godown = c.godownId() == null ? null : godowns.find(firmId, c.godownId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.GODOWN_NOT_FOUND));
        for (SavePurchaseCommand.OneOff o : choices.oneOffs()) {
            if (o.expenseCategoryId() != null) {
                ledger.findCategory(firmId, o.expenseCategoryId()).filter(ExpenseCategory::isActive)
                        .orElseThrow(() -> ApiException.of(MandiErrorCode.EXPENSE_CATEGORY_NOT_FOUND));
            }
        }

        p.setPurchaseDate(c.purchaseDate());
        p.setFirmMandiId(firmMandi.getId());
        p.setFarmerId(farmer == null ? null : farmer.getId());
        p.setCropId(crop == null ? null : crop.cropId());
        p.setGodownId(godown == null ? null : godown.getId());
        p.setWeightInputMode(mode);
        p.setBagCount(bagCount);
        // A typed bag weight is the transaction's; the calculation says whether it replaced a default.
        p.setBagWeightKg(bagWeight);
        p.setBagWeightSource(bagWeight == null ? null : BagWeightSource.TRANSACTION);
        p.setExtraWeightKg(mode == WeightInputMode.BAGS && extra != null && extra.signum() > 0 ? extra : null);
        p.setActualWeightKg(actual);
        p.setRate(rate);
        p.setRateUnit(rateUnit);
        p.setVehicleCount(vehicles == null ? 1 : vehicles);
        p.setVariety(variety);
        p.setMoisturePercent(moisture);
        p.setQualityNote(quality);
        p.setLotRef(lotRef);
        p.setVehicleNo(vehicleNo);
        p.setWeighmentRef(weighmentRef);
        p.setNotes(notes);

        PurchaseCalculations.Rules rules = calculations.rules(firmId, firmMandi, p.getCropId(), p.getPurchaseDate());
        PurchaseSettings used = PurchaseCalculations.withOneOffs(rules, choices);
        PurchaseCalculation calc = PurchaseCalculations.calculate(used, p, choices);
        calculations.store(p, rules, used, calc, choices, c.actorUserId(), false);
    }

    /** The user's charge changes: optional rules added, one-off lines, removals and overrides (PRD 9.5). */
    private static PurchaseCalculations.Choices choices(List<FieldViolation> problems, SavePurchaseCommand c) {
        List<SavePurchaseCommand.OneOff> oneOffs = new ArrayList<>();
        Set<String> keys = new HashSet<>();
        List<SavePurchaseCommand.OneOff> given = Objects.requireNonNullElse(c.oneOffs(), List.of());
        if (given.size() > MAX_ONE_OFFS) {
            problems.add(new FieldViolation("oneOffs", FieldErrorCode.OUT_OF_RANGE, "Too many one-off lines."));
            given = List.of();
        }
        for (int i = 0; i < given.size(); i++) {
            SavePurchaseCommand.OneOff o = given.get(i);
            String field = "oneOffs[" + i + "]";
            String key = PurchaseFields.tidy(o.key());
            String name = PurchaseFields.tidy(o.nameEn());
            if (key == null || key.length() > 60 || !keys.add(key)) {
                problems.add(new FieldViolation(field + ".key", FieldErrorCode.INVALID_VALUE, "Each one-off line needs its own key."));
            }
            if (name == null) {
                problems.add(new FieldViolation(field + ".nameEn", FieldErrorCode.REQUIRED, "Enter the name."));
            } else if (name.length() > 100) {
                problems.add(new FieldViolation(field + ".nameEn", FieldErrorCode.TOO_LONG, "The name is too long."));
            }
            BigDecimal amount = o.amount() == null ? null : PurchaseFields.decimal(problems, field + ".amount", o.amount(), 2,
                    BigDecimal.ZERO, false, PurchaseFields.MAX_AMOUNT, "Enter an amount of zero or more.");
            if (o.amount() == null) {
                problems.add(new FieldViolation(field + ".amount", FieldErrorCode.REQUIRED, "Enter the amount."));
            }
            ChargeTreatment treatment = o.treatment();
            if (treatment != ChargeTreatment.DEDUCT_FROM_FARMER && treatment != ChargeTreatment.FIRM_PAYS) {
                problems.add(new FieldViolation(field + ".treatment", FieldErrorCode.INVALID_VALUE,
                        "Choose who pays: deducted from the farmer or paid by the firm."));
            }
            if (treatment == ChargeTreatment.FIRM_PAYS && o.expenseCategoryId() == null) {
                problems.add(new FieldViolation(field + ".expenseCategoryId", FieldErrorCode.REQUIRED,
                        "Choose the expense category."));
            }
            oneOffs.add(new SavePurchaseCommand.OneOff(key, name, PurchaseFields.tidy(o.nameHi()), amount, treatment,
                    treatment == ChargeTreatment.FIRM_PAYS ? o.expenseCategoryId() : null));
        }

        List<SavePurchaseCommand.LineChoice> lines = new ArrayList<>();
        List<SavePurchaseCommand.LineChoice> givenLines = Objects.requireNonNullElse(c.lines(), List.of());
        for (int i = 0; i < givenLines.size(); i++) {
            SavePurchaseCommand.LineChoice l = givenLines.get(i);
            String field = "lines[" + i + "]";
            if (PurchaseFields.tidy(l.ruleId()) == null) {
                problems.add(new FieldViolation(field + ".ruleId", FieldErrorCode.REQUIRED, "Say which line this is."));
                continue;
            }
            BigDecimal override = l.removed() ? null : PurchaseFields.decimal(problems, field + ".overrideAmount",
                    l.overrideAmount(), 2, BigDecimal.ZERO, false, PurchaseFields.MAX_AMOUNT, "Enter an amount of zero or more.");
            String reason = override == null ? null : PurchaseFields.tidy(l.overrideReason());
            if (override != null && reason == null) {
                problems.add(new FieldViolation(field + ".overrideReason", FieldErrorCode.REQUIRED,
                        "Give a reason for changing the amount."));
            }
            if (l.removed() || override != null) {
                lines.add(new SavePurchaseCommand.LineChoice(l.ruleId().strip(), l.removed(), override, reason));
            }
        }
        List<UUID> added = Objects.requireNonNullElse(c.addedRuleIds(), List.<UUID>of()).stream()
                .filter(Objects::nonNull).distinct().toList();
        return new PurchaseCalculations.Choices(added, oneOffs, lines);
    }

    // ---- audit -----------------------------------------------------------------

    /** What the audit log keeps of a purchase: the inputs and the totals. */
    static Map<String, Object> summary(Purchase p) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("purchaseDate", String.valueOf(p.getPurchaseDate()));
        map.put("status", p.getStatus().name());
        putIf(map, "purchaseNo", p.getPurchaseNo());
        putIf(map, "farmerId", p.getFarmerId());
        putIf(map, "cropId", p.getCropId());
        putIf(map, "godownId", p.getGodownId());
        map.put("weightMode", p.getWeightInputMode().name());
        putIf(map, "bagCount", p.getBagCount());
        putIf(map, "bagWeightKg", plain(p.getBagWeightKg()));
        putIf(map, "extraWeightKg", plain(p.getExtraWeightKg()));
        putIf(map, "actualWeightKg", plain(p.getActualWeightKg()));
        putIf(map, "rate", plain(p.getRate()));
        putIf(map, "rateUnit", p.getRateUnit() == null ? null : p.getRateUnit().name());
        putIf(map, "netWeightKg", plain(p.getNetWeightKg()));
        putIf(map, "grossAmount", plain(p.getGrossAmount()));
        putIf(map, "farmerDeductionsTotal", plain(p.getFarmerDeductionsTotal()));
        putIf(map, "firmChargesTotal", plain(p.getFirmChargesTotal()));
        putIf(map, "netPayable", plain(p.getNetPayable()));
        return map;
    }

    private static String plain(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }

    private static void putIf(Map<String, Object> map, String key, Object value) {
        if (value != null) {
            map.put(key, value);
        }
    }
}
