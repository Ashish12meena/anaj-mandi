package com.mandi.application.service.admin;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.PublishStandardSettingsUseCase;
import com.mandi.application.port.in.RemoveStandardRuleUseCase;
import com.mandi.application.port.in.SaveStandardBagWeightUseCase;
import com.mandi.application.port.in.SaveStandardChargeUseCase;
import com.mandi.application.port.in.SaveStandardRoundingRuleUseCase;
import com.mandi.application.port.in.SaveStandardWeightRuleUseCase;
import com.mandi.application.port.in.UpdateStandardMandiSettingsUseCase;
import com.mandi.application.port.in.dto.AdminMandiDetailResult;
import com.mandi.application.port.in.dto.PublishStandardSettingsCommand;
import com.mandi.application.port.in.dto.RemoveStandardRuleCommand;
import com.mandi.application.port.in.dto.SaveStandardBagWeightCommand;
import com.mandi.application.port.in.dto.SaveStandardChargeCommand;
import com.mandi.application.port.in.dto.SaveStandardRoundingRuleCommand;
import com.mandi.application.port.in.dto.SaveStandardWeightRuleCommand;
import com.mandi.application.port.in.dto.UpdateStandardMandiSettingsCommand;
import com.mandi.application.port.out.AdminMandiRepositoryPort;
import com.mandi.application.port.out.CropRepositoryPort;
import com.mandi.application.port.out.MandiRepositoryPort;
import com.mandi.application.port.out.StandardSettingsRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.masters.Crop;
import com.mandi.domain.entity.masters.Mandi;
import com.mandi.domain.entity.masters.StandardChargeRule;
import com.mandi.domain.entity.masters.StandardCropDefault;
import com.mandi.domain.entity.masters.StandardRoundingRule;
import com.mandi.domain.entity.masters.StandardWeightDeductionRule;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.ChargeAppliesTo;
import com.mandi.domain.enums.ChargeBasis;
import com.mandi.domain.enums.ChargeTreatment;
import com.mandi.domain.enums.ExpenseCategoryKey;
import com.mandi.domain.enums.PartBagMode;
import com.mandi.domain.enums.WeightDeductionBasis;

/**
 * A supported mandi's standard settings and "Publish to firms" (PRD 5.1; db/migration/V1_03__masters.sql).
 *
 * <p>Standard rules are templates with no dates: a change edits the row in place (it keeps its id,
 * so a firm's copy still matches it) and a removal deactivates it. Every change marks the row with
 * the next version ({@code changed_in_version} = published version + 1) and the mandi as edited.
 * Firms that already use the mandi see nothing until the administrator publishes: the version goes
 * up and they see "Updated standard charges available" (applied by the owner from a date,
 * {@code service.firm.StandardUpdateService}). A firm that adds the mandi copies the current rows,
 * published or not. The amount weight basis and part-filled bag rule are copied only when a firm
 * adds the mandi. Every change is in the platform audit log (firm_id null).
 */
@Service
class StandardSettingsAdminService implements SaveStandardChargeUseCase, SaveStandardWeightRuleUseCase,
        SaveStandardRoundingRuleUseCase, SaveStandardBagWeightUseCase, RemoveStandardRuleUseCase,
        UpdateStandardMandiSettingsUseCase, PublishStandardSettingsUseCase {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    /** numeric(14,4): below 10^10. */
    private static final BigDecimal MAX_RATE = new BigDecimal("10000000000");
    /** numeric(12,4): below 10^8. */
    private static final BigDecimal MAX_VALUE = new BigDecimal("100000000");
    private static final BigDecimal MAX_BAG_KG = new BigDecimal("1000");

    private final AdminMandiRepositoryPort mandis;
    private final MandiRepositoryPort standard;
    private final StandardSettingsRepositoryPort rules;
    private final CropRepositoryPort crops;
    private final AdminAccess access;
    private final AdminMandiDetails details;
    private final AuditRecorder audit;
    private final Clock clock;

    StandardSettingsAdminService(AdminMandiRepositoryPort mandis, MandiRepositoryPort standard, StandardSettingsRepositoryPort rules,
                                 CropRepositoryPort crops, AdminAccess access, AdminMandiDetails details, AuditRecorder audit,
                                 Clock clock) {
        this.mandis = mandis;
        this.standard = standard;
        this.rules = rules;
        this.crops = crops;
        this.access = access;
        this.details = details;
        this.audit = audit;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ charges

    @Override
    @Transactional
    public AdminMandiDetailResult saveCharge(SaveStandardChargeCommand c) {
        long actor = c.adminUserId();
        access.requireAdmin(actor);
        Mandi mandi = mandi(c.mandiId());
        StandardChargeRule rule = c.ruleId() == null ? null
                : rules.findChargeRule(mandi.getId(), c.ruleId()).orElseThrow(() -> ApiException.of(MandiErrorCode.RULE_NOT_FOUND));
        ChargeAppliesTo appliesTo = rule != null ? rule.getAppliesTo() : c.appliesTo();

        List<FieldViolation> violations = new ArrayList<>();
        if (appliesTo == null) {
            violations.add(new FieldViolation("appliesTo", FieldErrorCode.REQUIRED, "Choose purchase or sale."));
        }
        String nameEn = clean(c.nameEn());
        if (nameEn == null) {
            violations.add(new FieldViolation("nameEn", FieldErrorCode.REQUIRED, "Enter the charge name."));
        }
        if (c.basis() == null) {
            violations.add(new FieldViolation("basis", FieldErrorCode.REQUIRED, "Choose how the charge is calculated."));
        }
        if (c.rate() == null) {
            violations.add(new FieldViolation("rate", FieldErrorCode.REQUIRED, "Enter the rate."));
        } else if (c.rate().signum() < 0 || c.rate().compareTo(MAX_RATE) >= 0 || decimals(c.rate()) > 4
                || c.basis() == ChargeBasis.PERCENT && c.rate().compareTo(HUNDRED) > 0) {
            violations.add(new FieldViolation("rate", FieldErrorCode.OUT_OF_RANGE,
                    "The rate is 0 or more, with up to 4 decimals; a percentage is at most 100."));
        }
        if (c.treatment() == null) {
            violations.add(new FieldViolation("treatment", FieldErrorCode.REQUIRED, "Choose who pays the charge."));
        } else if (appliesTo != null && !treatmentFits(appliesTo, c.treatment())) {
            violations.add(new FieldViolation("treatment", FieldErrorCode.INVALID_VALUE,
                    "This treatment does not apply to " + appliesTo.name().toLowerCase() + " charges."));
        }
        if (c.treatment() == ChargeTreatment.FIRM_PAYS && c.expenseCategoryKey() == null) {
            violations.add(new FieldViolation("expenseCategoryKey", FieldErrorCode.REQUIRED,
                    "Choose the expense category for a charge the firm pays."));
        }
        if (!violations.isEmpty()) {
            throw ApiException.invalid(violations);
        }
        Long cropId = systemCrop(c.cropId());
        ExpenseCategoryKey category = c.treatment() == ChargeTreatment.FIRM_PAYS ? c.expenseCategoryKey() : null;
        boolean autoApply = c.autoApply() == null || c.autoApply();
        int sortOrder = c.sortOrder() != null ? c.sortOrder()
                : rule != null ? (rule.getSortOrder() == null ? 0 : rule.getSortOrder())
                : standard.findActiveChargeRules(mandi.getId()).stream().mapToInt(r -> r.getSortOrder() == null ? 0 : r.getSortOrder())
                        .max().orElse(0) + 1;

        Map<String, Object> before = rule == null ? null : chargeTerms(rule);
        if (rule == null) {
            rule = new StandardChargeRule();
            rule.setMandiId(mandi.getId());
            rule.setAppliesTo(appliesTo);
            rule.setCreatedBy(actor);
        }
        rule.setCropId(cropId);
        rule.setNameEn(nameEn);
        rule.setNameHi(clean(c.nameHi()));
        rule.setDescription(clean(c.description()));
        rule.setBasis(c.basis());
        rule.setRate(c.rate());
        rule.setTreatment(c.treatment());
        rule.setExpenseCategoryKey(category);
        rule.setAutoApply(autoApply);
        rule.setSortOrder(sortOrder);
        Map<String, Object> after = chargeTerms(rule);
        if (after.equals(before)) {
            return details.of(mandi);
        }
        rule.setChangedInVersion(next(mandi));
        rule.setUpdatedBy(actor);
        rule = rules.save(rule);
        edited(mandi, actor);
        audit.record(null, actor, "standard_charge_rule", rule.getId(), AuditAction.ADMIN_CHANGE, before, after, null);
        return details.of(mandi);
    }

    // ------------------------------------------------------------------ weight deduction

    @Override
    @Transactional
    public AdminMandiDetailResult saveWeightRule(SaveStandardWeightRuleCommand c) {
        long actor = c.adminUserId();
        access.requireAdmin(actor);
        Mandi mandi = mandi(c.mandiId());
        StandardWeightDeductionRule rule = c.ruleId() == null ? null
                : rules.findWeightRule(mandi.getId(), c.ruleId()).orElseThrow(() -> ApiException.of(MandiErrorCode.RULE_NOT_FOUND));

        List<FieldViolation> violations = new ArrayList<>();
        if (c.basis() == null) {
            violations.add(new FieldViolation("basis", FieldErrorCode.REQUIRED, "Choose how the weight is deducted."));
        }
        if (c.value() == null) {
            violations.add(new FieldViolation("value", FieldErrorCode.REQUIRED, "Enter the value."));
        } else if (c.value().signum() < 0 || c.value().compareTo(MAX_VALUE) >= 0 || decimals(c.value()) > 4
                || c.basis() == WeightDeductionBasis.PERCENT_OF_GROSS && c.value().compareTo(HUNDRED) > 0) {
            violations.add(new FieldViolation("value", FieldErrorCode.OUT_OF_RANGE,
                    "The value is 0 or more, with up to 4 decimals; a percentage is at most 100."));
        }
        if (!violations.isEmpty()) {
            throw ApiException.invalid(violations);
        }
        Long cropId = systemCrop(c.cropId());

        Map<String, Object> before = rule == null ? null : weightTerms(rule);
        if (rule == null) {
            rule = new StandardWeightDeductionRule();
            rule.setMandiId(mandi.getId());
            rule.setCreatedBy(actor);
        }
        rule.setCropId(cropId);
        rule.setBasis(c.basis());
        rule.setValue(c.value());
        Map<String, Object> after = weightTerms(rule);
        if (after.equals(before)) {
            return details.of(mandi);
        }
        rule.setChangedInVersion(next(mandi));
        rule.setUpdatedBy(actor);
        rule = rules.save(rule);
        edited(mandi, actor);
        audit.record(null, actor, "standard_weight_deduction_rule", rule.getId(), AuditAction.ADMIN_CHANGE, before, after, null);
        return details.of(mandi);
    }

    // ------------------------------------------------------------------ rounding

    @Override
    @Transactional
    public AdminMandiDetailResult saveRoundingRule(SaveStandardRoundingRuleCommand c) {
        long actor = c.adminUserId();
        access.requireAdmin(actor);
        Mandi mandi = mandi(c.mandiId());
        StandardRoundingRule rule = c.ruleId() == null ? null
                : rules.findRoundingRule(mandi.getId(), c.ruleId()).orElseThrow(() -> ApiException.of(MandiErrorCode.RULE_NOT_FOUND));

        List<FieldViolation> violations = new ArrayList<>();
        if (rule == null && c.target() == null) {
            violations.add(new FieldViolation("target", FieldErrorCode.REQUIRED, "Choose what is rounded."));
        }
        if (c.mode() == null) {
            violations.add(new FieldViolation("mode", FieldErrorCode.REQUIRED, "Choose how it is rounded."));
        }
        if (c.precision() == null) {
            violations.add(new FieldViolation("precision", FieldErrorCode.REQUIRED, "Enter the precision."));
        } else if (c.precision().signum() <= 0 || c.precision().compareTo(MAX_VALUE) >= 0 || decimals(c.precision()) > 4) {
            violations.add(new FieldViolation("precision", FieldErrorCode.OUT_OF_RANGE,
                    "The precision is more than 0, with up to 4 decimals, e.g. 1, 0.5 or 0.01."));
        }
        if (!violations.isEmpty()) {
            throw ApiException.invalid(violations);
        }
        if (rule == null && standard.findActiveRoundingRules(mandi.getId()).stream().anyMatch(r -> r.getTarget() == c.target())) {
            throw ApiException.of(MandiErrorCode.STANDARD_RULE_TAKEN);   // one rule per target (std_rounding_target_uq)
        }

        Map<String, Object> before = rule == null ? null : roundingTerms(rule);
        if (rule == null) {
            rule = new StandardRoundingRule();
            rule.setMandiId(mandi.getId());
            rule.setTarget(c.target());
            rule.setCreatedBy(actor);
        }
        rule.setPrecision(c.precision());
        rule.setMode(c.mode());
        Map<String, Object> after = roundingTerms(rule);
        if (after.equals(before)) {
            return details.of(mandi);
        }
        rule.setChangedInVersion(next(mandi));
        rule.setUpdatedBy(actor);
        rule = rules.save(rule);
        edited(mandi, actor);
        audit.record(null, actor, "standard_rounding_rule", rule.getId(), AuditAction.ADMIN_CHANGE, before, after, null);
        return details.of(mandi);
    }

    // ------------------------------------------------------------------ bag weights

    @Override
    @Transactional
    public AdminMandiDetailResult saveBagWeight(SaveStandardBagWeightCommand c) {
        long actor = c.adminUserId();
        access.requireAdmin(actor);
        Mandi mandi = mandi(c.mandiId());
        StandardCropDefault rule = c.ruleId() == null ? null
                : rules.findBagWeight(mandi.getId(), c.ruleId()).orElseThrow(() -> ApiException.of(MandiErrorCode.RULE_NOT_FOUND));

        List<FieldViolation> violations = new ArrayList<>();
        if (rule == null && c.cropId() == null) {
            violations.add(new FieldViolation("cropId", FieldErrorCode.REQUIRED, "Choose the crop."));
        }
        BigDecimal kg = c.bagWeightKg();
        if (kg == null) {
            violations.add(new FieldViolation("bagWeightKg", FieldErrorCode.REQUIRED, "Enter the bag weight."));
        } else if (kg.signum() <= 0 || kg.compareTo(MAX_BAG_KG) > 0 || decimals(kg) > 3) {
            violations.add(new FieldViolation("bagWeightKg", FieldErrorCode.OUT_OF_RANGE,
                    "Bag weight is more than 0 and at most 1000 kg, with up to 3 decimals."));
        }
        if (!violations.isEmpty()) {
            throw ApiException.invalid(violations);
        }
        Long cropId = rule != null ? rule.getCropId() : systemCrop(c.cropId());
        if (rule == null && standard.findActiveCropDefaults(mandi.getId()).stream().anyMatch(r -> r.getCropId().equals(cropId))) {
            throw ApiException.of(MandiErrorCode.STANDARD_RULE_TAKEN);   // one bag weight per crop (std_crop_defaults_uq)
        }

        Map<String, Object> before = rule == null ? null : Map.of("cropId", rule.getCropId(), "bagWeightKg", rule.getBagWeightKg().stripTrailingZeros().toPlainString());
        if (rule == null) {
            rule = new StandardCropDefault();
            rule.setMandiId(mandi.getId());
            rule.setCropId(cropId);
            rule.setCreatedBy(actor);
        } else if (rule.getBagWeightKg().compareTo(kg) == 0) {
            return details.of(mandi);
        }
        rule.setBagWeightKg(kg);
        rule.setChangedInVersion(next(mandi));
        rule.setUpdatedBy(actor);
        rule = rules.save(rule);
        edited(mandi, actor);
        audit.record(null, actor, "standard_crop_default", rule.getId(), AuditAction.ADMIN_CHANGE, before,
                Map.of("cropId", cropId, "bagWeightKg", kg.stripTrailingZeros().toPlainString()), null);
        return details.of(mandi);
    }

    // ------------------------------------------------------------------ remove

    @Override
    @Transactional
    public AdminMandiDetailResult removeRule(RemoveStandardRuleCommand c) {
        long actor = c.adminUserId();
        access.requireAdmin(actor);
        Mandi mandi = mandi(c.mandiId());
        if (c.ruleId() == null || c.kind() == null) {
            throw ApiException.of(MandiErrorCode.RULE_NOT_FOUND);
        }
        long id = mandi.getId();
        int version = next(mandi);
        String entity;
        Long ruleId;
        switch (c.kind()) {
            case CHARGE -> {
                StandardChargeRule r = rules.findChargeRule(id, c.ruleId()).orElseThrow(() -> ApiException.of(MandiErrorCode.RULE_NOT_FOUND));
                if (mandi.isAppDefault() && standard.findActiveChargeRules(id).size() == 1) {
                    throw ApiException.of(MandiErrorCode.MANDI_IS_APP_DEFAULT);   // the app default keeps standard charges
                }
                r.setActive(false);
                r.setChangedInVersion(version);
                r.setUpdatedBy(actor);
                entity = "standard_charge_rule";
                ruleId = rules.save(r).getId();
            }
            case WEIGHT_RULE -> {
                StandardWeightDeductionRule r = rules.findWeightRule(id, c.ruleId()).orElseThrow(() -> ApiException.of(MandiErrorCode.RULE_NOT_FOUND));
                r.setActive(false);
                r.setChangedInVersion(version);
                r.setUpdatedBy(actor);
                entity = "standard_weight_deduction_rule";
                ruleId = rules.save(r).getId();
            }
            case ROUNDING_RULE -> {
                StandardRoundingRule r = rules.findRoundingRule(id, c.ruleId()).orElseThrow(() -> ApiException.of(MandiErrorCode.RULE_NOT_FOUND));
                r.setActive(false);
                r.setChangedInVersion(version);
                r.setUpdatedBy(actor);
                entity = "standard_rounding_rule";
                ruleId = rules.save(r).getId();
            }
            case BAG_WEIGHT -> {
                StandardCropDefault r = rules.findBagWeight(id, c.ruleId()).orElseThrow(() -> ApiException.of(MandiErrorCode.RULE_NOT_FOUND));
                r.setActive(false);
                r.setChangedInVersion(version);
                r.setUpdatedBy(actor);
                entity = "standard_crop_default";
                ruleId = rules.save(r).getId();
            }
            default -> throw new IllegalStateException("Unknown kind " + c.kind());
        }
        edited(mandi, actor);
        audit.record(null, actor, entity, ruleId, AuditAction.ADMIN_CHANGE, Map.of("isActive", true), Map.of("isActive", false), null);
        return details.of(mandi);
    }

    // ------------------------------------------------------------------ mandi-level settings

    @Override
    @Transactional
    public AdminMandiDetailResult updateMandiSettings(UpdateStandardMandiSettingsCommand c) {
        long actor = c.adminUserId();
        access.requireAdmin(actor);
        Mandi mandi = mandi(c.mandiId());
        List<FieldViolation> violations = new ArrayList<>();
        if (c.amountWeightBasis() == null) {
            violations.add(new FieldViolation("amountWeightBasis", FieldErrorCode.REQUIRED, "Choose the weight amounts are worked out on."));
        }
        if (c.partBagMode() == null) {
            violations.add(new FieldViolation("partBagMode", FieldErrorCode.REQUIRED, "Choose when a part-filled bag counts."));
        }
        BigDecimal minKg = c.partBagMode() == PartBagMode.FROM_KG ? c.partBagMinKg() : null;
        if (c.partBagMode() == PartBagMode.FROM_KG
                && (minKg == null || minKg.signum() <= 0 || minKg.compareTo(MAX_BAG_KG) > 0 || decimals(minKg) > 3)) {
            violations.add(new FieldViolation("partBagMinKg", minKg == null ? FieldErrorCode.REQUIRED : FieldErrorCode.OUT_OF_RANGE,
                    "Enter the loose weight from which a part-filled bag counts, more than 0 and at most 1000 kg."));
        }
        if (!violations.isEmpty()) {
            throw ApiException.invalid(violations);
        }
        Map<String, Object> before = new LinkedHashMap<>();
        Map<String, Object> after = new LinkedHashMap<>();
        change("amountWeightBasis", mandi.getAmountWeightBasis(), c.amountWeightBasis(), before, after);
        change("partBagMode", mandi.getPartBagMode(), c.partBagMode(), before, after);
        change("partBagMinKg", plain(mandi.getPartBagMinKg()), plain(minKg), before, after);
        if (after.isEmpty()) {
            return details.of(mandi);
        }
        mandi.setAmountWeightBasis(c.amountWeightBasis());
        mandi.setPartBagMode(c.partBagMode());
        mandi.setPartBagMinKg(minKg);
        edited(mandi, actor);
        audit.record(null, actor, "mandi", mandi.getId(), AuditAction.ADMIN_CHANGE, before, after, null);
        return details.of(mandi);
    }

    // ------------------------------------------------------------------ publish

    @Override
    @Transactional
    public AdminMandiDetailResult publish(PublishStandardSettingsCommand c) {
        long actor = c.adminUserId();
        access.requireAdmin(actor);
        Mandi mandi = mandi(c.mandiId());
        if (!mandi.isActive()) {
            throw ApiException.of(MandiErrorCode.MANDI_INACTIVE);
        }
        if (standard.findActiveChargeRules(mandi.getId()).isEmpty()) {
            throw ApiException.of(MandiErrorCode.MANDI_NOT_SET_UP);
        }
        Instant edited = mandi.getStandardSettingsEditedAt();
        Instant published = mandi.getStandardSettingsPublishedAt();
        if (edited == null || (published != null && !edited.isAfter(published))) {
            throw ApiException.of(MandiErrorCode.NOTHING_TO_PUBLISH);
        }
        int from = mandi.getStandardSettingsVersion();
        mandi.setStandardSettingsVersion(from + 1);
        mandi.setStandardSettingsPublishedAt(Instant.now(clock).isAfter(edited) ? Instant.now(clock) : edited.plusNanos(1_000));
        mandi.setUpdatedBy(actor);
        mandi = mandis.save(mandi);
        audit.record(null, actor, "mandi", mandi.getId(), AuditAction.PUBLISH_STANDARD,
                Map.of("standardSettingsVersion", from), Map.of("standardSettingsVersion", from + 1), null);
        return details.of(mandi);
    }

    // ------------------------------------------------------------------ helpers

    private Mandi mandi(UUID mandiId) {
        if (mandiId == null) {
            throw ApiException.of(MandiErrorCode.MANDI_NOT_FOUND);
        }
        return mandis.find(mandiId).orElseThrow(() -> ApiException.of(MandiErrorCode.MANDI_NOT_FOUND));
    }

    /** The version an edit belongs to: the next one to publish. */
    private static int next(Mandi mandi) {
        return mandi.getStandardSettingsVersion() + 1;
    }

    /**
     * Marks the mandi as having unpublished changes. Always after the last publish, even when the
     * clock reads the same instant, so "unpublished changes" never misses an edit.
     */
    private void edited(Mandi mandi, long actor) {
        Instant now = Instant.now(clock);
        Instant published = mandi.getStandardSettingsPublishedAt();
        mandi.setStandardSettingsEditedAt(published != null && !now.isAfter(published) ? published.plusNanos(1_000) : now);
        mandi.setUpdatedBy(actor);
        mandis.save(mandi);
    }

    /** A system crop (standard rules use system crops only); null = all crops. */
    private Long systemCrop(UUID cropId) {
        if (cropId == null) {
            return null;
        }
        return crops.findSystem(cropId).filter(Crop::isActive).map(Crop::getId)
                .orElseThrow(() -> ApiException.of(MandiErrorCode.CROP_NOT_FOUND));
    }

    private static boolean treatmentFits(ChargeAppliesTo appliesTo, ChargeTreatment treatment) {
        return switch (appliesTo) {
            case PURCHASE -> treatment == ChargeTreatment.DEDUCT_FROM_FARMER || treatment == ChargeTreatment.FIRM_PAYS;
            case SALE -> treatment == ChargeTreatment.DEDUCT_FROM_INVOICE || treatment == ChargeTreatment.FIRM_PAYS
                    || treatment == ChargeTreatment.OTHER_PARTY;
        };
    }

    private static Map<String, Object> chargeTerms(StandardChargeRule r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("appliesTo", r.getAppliesTo());
        m.put("cropId", r.getCropId());
        m.put("nameEn", r.getNameEn());
        m.put("nameHi", r.getNameHi());
        m.put("description", r.getDescription());
        m.put("basis", r.getBasis());
        m.put("rate", plain(r.getRate()));
        m.put("treatment", r.getTreatment());
        m.put("expenseCategoryKey", r.getExpenseCategoryKey());
        m.put("autoApply", r.isAutoApply());
        m.put("sortOrder", r.getSortOrder());
        return m;
    }

    private static Map<String, Object> weightTerms(StandardWeightDeductionRule r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("cropId", r.getCropId());
        m.put("basis", r.getBasis());
        m.put("value", plain(r.getValue()));
        return m;
    }

    private static Map<String, Object> roundingTerms(StandardRoundingRule r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("target", r.getTarget());
        m.put("precision", plain(r.getPrecision()));
        m.put("mode", r.getMode());
        return m;
    }

    private static String plain(BigDecimal value) {
        return value == null ? null : value.stripTrailingZeros().toPlainString();
    }

    private static void change(String field, Object old, Object now, Map<String, Object> before, Map<String, Object> after) {
        if (!Objects.equals(old, now)) {
            before.put(field, old);
            after.put(field, now);
        }
    }

    private static int decimals(BigDecimal value) {
        return Math.max(0, value.stripTrailingZeros().scale());
    }

    /** Trimmed, inner spaces collapsed; blank = null. */
    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.strip().replaceAll("\\s+", " ");
    }
}
