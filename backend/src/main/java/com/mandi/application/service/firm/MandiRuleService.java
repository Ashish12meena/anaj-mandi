package com.mandi.application.service.firm;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.EndMandiRuleUseCase;
import com.mandi.application.port.in.GetMandiRulesUseCase;
import com.mandi.application.port.in.SaveChargeRuleUseCase;
import com.mandi.application.port.in.SaveRoundingRuleUseCase;
import com.mandi.application.port.in.SaveWeightRuleUseCase;
import com.mandi.application.port.in.SetMandiBagWeightUseCase;
import com.mandi.application.port.in.dto.EndMandiRuleCommand;
import com.mandi.application.port.in.dto.MandiRulesQuery;
import com.mandi.application.port.in.dto.MandiRulesResult;
import com.mandi.application.port.in.dto.SaveChargeRuleCommand;
import com.mandi.application.port.in.dto.SaveRoundingRuleCommand;
import com.mandi.application.port.in.dto.SaveWeightRuleCommand;
import com.mandi.application.port.in.dto.SetMandiBagWeightCommand;
import com.mandi.application.port.out.FirmSettingsRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.settings.ChargeRule;
import com.mandi.domain.entity.settings.FirmMandi;
import com.mandi.domain.entity.settings.MandiCropDefault;
import com.mandi.domain.entity.settings.RoundingRule;
import com.mandi.domain.entity.settings.WeightDeductionRule;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.ChargeAppliesTo;
import com.mandi.domain.enums.ChargeBasis;
import com.mandi.domain.enums.ChargeTreatment;
import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.WeightDeductionBasis;
import com.mandi.domain.policy.RuleDates;

/**
 * A firm mandi's effective-dated rules (PRD 5.4-5.8): charges, weight deductions, rounding and
 * bag weights. Any member reads them; only an owner changes them.
 *
 * <p>A rule is never edited (sql/v1/06_settings.sql). Changing one ends it the day before the
 * new date and starts a new rule on that date ({@link RuleDates}); stopping one only ends it.
 * Dates must be after the lock date. Every change is audited and bumps
 * {@code firms.settings_changed_at}. Each write locks the firm mandi first, so two owners
 * changing the same mandi take turns.
 */
@Service
class MandiRuleService implements GetMandiRulesUseCase, SaveChargeRuleUseCase, SaveWeightRuleUseCase,
        SaveRoundingRuleUseCase, EndMandiRuleUseCase, SetMandiBagWeightUseCase {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    /** numeric(14,4): 10 digits before the point. */
    private static final BigDecimal MAX_RATE = new BigDecimal("10000000000");
    /** numeric(12,4): 8 digits before the point. */
    private static final BigDecimal MAX_VALUE = new BigDecimal("100000000");
    private static final BigDecimal MAX_BAG_KG = new BigDecimal("1000");

    private final FirmSettingsRepositoryPort settings;
    private final FirmAccess access;
    private final MandiSettingsAccess mandiAccess;
    private final AuditRecorder audit;

    MandiRuleService(FirmSettingsRepositoryPort settings, FirmAccess access, MandiSettingsAccess mandiAccess,
                     AuditRecorder audit) {
        this.settings = settings;
        this.access = access;
        this.mandiAccess = mandiAccess;
        this.audit = audit;
    }

    @Override
    @Transactional(readOnly = true)
    public MandiRulesResult get(MandiRulesQuery query) {
        MembershipRole role = access.roleOf(query.firmId(), query.actorUserId());
        return mandiAccess.rules(query.firmId(), role, mandiAccess.firmMandi(query.firmId(), query.mandiId()));
    }

    // ------------------------------------------------------------------ charges

    @Override
    @Transactional
    public MandiRulesResult save(SaveChargeRuleCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        FirmMandi firmMandi = mandiAccess.lockForOwner(firmId, actor, c.mandiId());
        LocalDate from = mandiAccess.openDate(firmId, c.effectiveFrom(), "effectiveFrom");
        ChargeRule old = c.ruleId() == null ? null : current(settings.findChargeRule(firmMandi.getId(), c.ruleId()).orElse(null));
        ChargeAppliesTo appliesTo = old != null ? old.getAppliesTo() : c.appliesTo();

        List<FieldViolation> violations = new ArrayList<>();
        if (appliesTo == null) {
            violations.add(new FieldViolation("appliesTo", FieldErrorCode.REQUIRED, "Choose purchase or sale."));
        }
        String nameEn = name(c.nameEn(), violations);
        rate(c.basis(), c.rate(), violations);
        if (c.treatment() == null) {
            violations.add(new FieldViolation("treatment", FieldErrorCode.REQUIRED, "Choose who pays the charge."));
        } else if (appliesTo != null && !treatmentFits(appliesTo, c.treatment())) {
            violations.add(new FieldViolation("treatment", FieldErrorCode.INVALID_VALUE,
                    "This treatment does not apply to " + appliesTo.name().toLowerCase() + " charges."));
        }
        if (c.treatment() == ChargeTreatment.FIRM_PAYS && c.expenseCategoryId() == null) {
            violations.add(new FieldViolation("expenseCategoryId", FieldErrorCode.REQUIRED,
                    "Choose the expense category for a charge the firm pays."));
        }
        if (!violations.isEmpty()) {
            throw ApiException.invalid(violations);
        }

        ChargeRule rule = new ChargeRule();
        rule.setFirmId(firmId);
        rule.setFirmMandiId(firmMandi.getId());
        rule.setAppliesTo(appliesTo);
        rule.setCropId(mandiAccess.cropId(firmId, c.cropId()));
        rule.setNameEn(nameEn);
        rule.setNameHi(blankToNull(c.nameHi()));
        rule.setDescription(blankToNull(c.description()));
        rule.setBasis(c.basis());
        rule.setRate(c.rate());
        rule.setTreatment(c.treatment());
        rule.setExpenseCategoryId(c.treatment() == ChargeTreatment.FIRM_PAYS ? mandiAccess.expenseCategoryId(firmId, c.expenseCategoryId()) : null);
        rule.setAutoApply(c.autoApply() == null || c.autoApply());
        rule.setEffectiveFrom(from);
        rule.setCreatedBy(actor);

        if (old == null) {
            rule.setSortOrder(settings.findChargeRules(firmMandi.getId()).stream().filter(r -> r.getAppliesTo() == appliesTo)
                    .mapToInt(ChargeRule::getSortOrder).max().orElse(0) + 1);
        } else {
            if (sameTerms(old, rule)) {
                return mandiAccess.rules(firmId, MembershipRole.OWNER, firmMandi);
            }
            rule.setSortOrder(old.getSortOrder());
            rule.setSourceStandardRuleId(old.getSourceStandardRuleId());
            Map<String, Object> ended = end(old.getEffectiveFrom(), from, old::setActive, old::setEffectiveTo);
            old.setUpdatedBy(actor);
            settings.saveChargeRule(old);
            audit.record(firmId, actor, "charge_rule", old.getId(), AuditAction.UPDATE, openState(), ended, null);
        }
        rule = settings.saveChargeRule(rule);
        audit.record(firmId, actor, "charge_rule", rule.getId(), AuditAction.CREATE, null, chargeTerms(rule, old), null);
        mandiAccess.settingsChanged(firmId);
        return mandiAccess.rules(firmId, MembershipRole.OWNER, firmMandi);
    }

    // ------------------------------------------------------------------ weight deductions

    @Override
    @Transactional
    public MandiRulesResult save(SaveWeightRuleCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        FirmMandi firmMandi = mandiAccess.lockForOwner(firmId, actor, c.mandiId());
        LocalDate from = mandiAccess.openDate(firmId, c.effectiveFrom(), "effectiveFrom");
        WeightDeductionRule old = c.ruleId() == null ? null
                : current(settings.findWeightDeductionRule(firmMandi.getId(), c.ruleId()).orElse(null));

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

        WeightDeductionRule rule = new WeightDeductionRule();
        rule.setFirmId(firmId);
        rule.setFirmMandiId(firmMandi.getId());
        rule.setCropId(mandiAccess.cropId(firmId, c.cropId()));
        rule.setBasis(c.basis());
        rule.setValue(c.value());
        rule.setEffectiveFrom(from);
        rule.setCreatedBy(actor);
        if (old != null) {
            if (Objects.equals(old.getCropId(), rule.getCropId()) && old.getBasis() == rule.getBasis()
                    && old.getValue().compareTo(rule.getValue()) == 0) {
                return mandiAccess.rules(firmId, MembershipRole.OWNER, firmMandi);
            }
            rule.setSourceStandardRuleId(old.getSourceStandardRuleId());
            Map<String, Object> ended = end(old.getEffectiveFrom(), from, old::setActive, old::setEffectiveTo);
            old.setUpdatedBy(actor);
            settings.saveWeightDeductionRule(old);
            audit.record(firmId, actor, "weight_deduction_rule", old.getId(), AuditAction.UPDATE, openState(), ended, null);
        }
        rule = settings.saveWeightDeductionRule(rule);
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("crop", rule.getCropId());
        after.put("basis", rule.getBasis().name());
        after.put("value", rule.getValue().toPlainString());
        after.put("effectiveFrom", from.toString());
        if (old != null) {
            after.put("replaces", old.getPublicId().toString());
        }
        audit.record(firmId, actor, "weight_deduction_rule", rule.getId(), AuditAction.CREATE, null, after, null);
        mandiAccess.settingsChanged(firmId);
        return mandiAccess.rules(firmId, MembershipRole.OWNER, firmMandi);
    }

    // ------------------------------------------------------------------ rounding

    @Override
    @Transactional
    public MandiRulesResult save(SaveRoundingRuleCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        FirmMandi firmMandi = mandiAccess.lockForOwner(firmId, actor, c.mandiId());
        LocalDate from = mandiAccess.openDate(firmId, c.effectiveFrom(), "effectiveFrom");
        RoundingRule old = c.ruleId() == null ? null : current(settings.findRoundingRule(firmMandi.getId(), c.ruleId()).orElse(null));

        List<FieldViolation> violations = new ArrayList<>();
        if (old == null && c.target() == null) {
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

        RoundingRule rule = new RoundingRule();
        rule.setFirmId(firmId);
        rule.setFirmMandiId(firmMandi.getId());
        rule.setTarget(old != null ? old.getTarget() : c.target());
        rule.setPrecision(c.precision());
        rule.setMode(c.mode());
        rule.setEffectiveFrom(from);
        rule.setCreatedBy(actor);
        if (old != null) {
            if (old.getMode() == rule.getMode() && old.getPrecision().compareTo(rule.getPrecision()) == 0) {
                return mandiAccess.rules(firmId, MembershipRole.OWNER, firmMandi);
            }
            rule.setSourceStandardRuleId(old.getSourceStandardRuleId());
            Map<String, Object> ended = end(old.getEffectiveFrom(), from, old::setActive, old::setEffectiveTo);
            old.setUpdatedBy(actor);
            settings.saveRoundingRule(old);
            audit.record(firmId, actor, "rounding_rule", old.getId(), AuditAction.UPDATE, openState(), ended, null);
        }
        // A second rule for the same target on the same dates fails here: RULE_OVERLAP.
        rule = settings.saveRoundingRule(rule);
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("target", rule.getTarget().name());
        after.put("precision", rule.getPrecision().toPlainString());
        after.put("mode", rule.getMode().name());
        after.put("effectiveFrom", from.toString());
        if (old != null) {
            after.put("replaces", old.getPublicId().toString());
        }
        audit.record(firmId, actor, "rounding_rule", rule.getId(), AuditAction.CREATE, null, after, null);
        mandiAccess.settingsChanged(firmId);
        return mandiAccess.rules(firmId, MembershipRole.OWNER, firmMandi);
    }

    // ------------------------------------------------------------------ stop a rule

    @Override
    @Transactional
    public MandiRulesResult end(EndMandiRuleCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        FirmMandi firmMandi = mandiAccess.lockForOwner(firmId, actor, c.mandiId());
        LocalDate from = mandiAccess.openDate(firmId, c.from(), "from");
        Long fm = firmMandi.getId();
        String entity;
        Long id;
        Map<String, Object> ended;
        LocalDate was;
        if (c.kind() == null) {
            throw ApiException.of(MandiErrorCode.RULE_NOT_FOUND);
        }
        switch (c.kind()) {
            case CHARGE -> {
                ChargeRule r = stoppable(settings.findChargeRule(fm, c.ruleId()).orElse(null), from);
                was = r.getEffectiveTo();
                ended = end(r.getEffectiveFrom(), from, r::setActive, r::setEffectiveTo);
                r.setUpdatedBy(actor);
                settings.saveChargeRule(r);
                entity = "charge_rule";
                id = r.getId();
            }
            case WEIGHT_DEDUCTION -> {
                WeightDeductionRule r = stoppable(settings.findWeightDeductionRule(fm, c.ruleId()).orElse(null), from);
                was = r.getEffectiveTo();
                ended = end(r.getEffectiveFrom(), from, r::setActive, r::setEffectiveTo);
                r.setUpdatedBy(actor);
                settings.saveWeightDeductionRule(r);
                entity = "weight_deduction_rule";
                id = r.getId();
            }
            case ROUNDING -> {
                RoundingRule r = stoppable(settings.findRoundingRule(fm, c.ruleId()).orElse(null), from);
                was = r.getEffectiveTo();
                ended = end(r.getEffectiveFrom(), from, r::setActive, r::setEffectiveTo);
                r.setUpdatedBy(actor);
                settings.saveRoundingRule(r);
                entity = "rounding_rule";
                id = r.getId();
            }
            default -> throw new IllegalStateException("kind " + c.kind());
        }
        audit.record(firmId, actor, entity, id, AuditAction.UPDATE, state(was), ended, null);
        mandiAccess.settingsChanged(firmId);
        return mandiAccess.rules(firmId, MembershipRole.OWNER, firmMandi);
    }

    // ------------------------------------------------------------------ bag weights

    @Override
    @Transactional
    public MandiRulesResult setBagWeight(SetMandiBagWeightCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        FirmMandi firmMandi = mandiAccess.lockForOwner(firmId, actor, c.mandiId());
        LocalDate from = mandiAccess.openDate(firmId, c.effectiveFrom(), "effectiveFrom");
        if (c.cropId() == null) {
            throw ApiException.invalid(List.of(new FieldViolation("cropId", FieldErrorCode.REQUIRED, "Choose the crop.")));
        }
        Long cropId = mandiAccess.cropId(firmId, c.cropId());
        BigDecimal weight = c.bagWeightKg();
        if (weight != null && (weight.signum() <= 0 || weight.compareTo(MAX_BAG_KG) > 0 || decimals(weight) > 3)) {
            throw ApiException.invalid(List.of(new FieldViolation("bagWeightKg", FieldErrorCode.OUT_OF_RANGE,
                    "Bag weight is more than 0 and at most 1000 kg, with up to 3 decimals.")));
        }
        MandiCropDefault open = settings.findBagWeights(firmMandi.getId()).stream()
                .filter(r -> r.isActive() && r.getEffectiveTo() == null && r.getCropId().equals(cropId))
                .findFirst().orElse(null);
        if (open == null && weight == null
                || open != null && weight != null && open.getBagWeightKg().compareTo(weight) == 0) {
            return mandiAccess.rules(firmId, MembershipRole.OWNER, firmMandi);
        }
        if (open != null) {
            Map<String, Object> ended = end(open.getEffectiveFrom(), from, open::setActive, open::setEffectiveTo);
            open.setUpdatedBy(actor);
            settings.saveBagWeight(open);
            audit.record(firmId, actor, "mandi_crop_default", open.getId(), AuditAction.UPDATE, openState(), ended, null);
        }
        if (weight != null) {
            MandiCropDefault row = new MandiCropDefault();
            row.setFirmId(firmId);
            row.setFirmMandiId(firmMandi.getId());
            row.setCropId(cropId);
            row.setBagWeightKg(weight);
            row.setEffectiveFrom(from);
            row.setSourceStandardRuleId(open == null ? null : open.getSourceStandardRuleId());
            row.setCreatedBy(actor);
            // A later bag weight for this crop already on these dates fails here: RULE_OVERLAP.
            row = settings.saveBagWeight(row);
            Map<String, Object> after = new LinkedHashMap<>();
            after.put("crop", cropId);
            after.put("bagWeightKg", weight.toPlainString());
            after.put("effectiveFrom", from.toString());
            if (open != null) {
                after.put("replaces", open.getPublicId().toString());
            }
            audit.record(firmId, actor, "mandi_crop_default", row.getId(), AuditAction.CREATE, null, after, null);
        }
        mandiAccess.settingsChanged(firmId);
        return mandiAccess.rules(firmId, MembershipRole.OWNER, firmMandi);
    }

    // ------------------------------------------------------------------ shared

    /** A rule that can still be changed or stopped: found, active and open-ended. */
    static <T> T current(T rule) {
        if (rule == null) {
            throw ApiException.of(MandiErrorCode.RULE_NOT_FOUND);
        }
        boolean open = switch (rule) {
            case ChargeRule r -> r.isActive() && r.getEffectiveTo() == null;
            case WeightDeductionRule r -> r.isActive() && r.getEffectiveTo() == null;
            case RoundingRule r -> r.isActive() && r.getEffectiveTo() == null;
            case MandiCropDefault r -> r.isActive() && r.getEffectiveTo() == null;
            default -> throw new IllegalArgumentException(rule.getClass().getName());
        };
        if (!open) {
            throw ApiException.of(MandiErrorCode.RULE_ENDED);
        }
        return rule;
    }

    /**
     * A rule that can be stopped from {@code from}: found, active, and still in force on that day -
     * open-ended, or closed by a later change on or after it. Stopping only ever shortens a rule, so
     * it never overlaps the rule that follows.
     */
    static <T> T stoppable(T rule, LocalDate from) {
        if (rule == null) {
            throw ApiException.of(MandiErrorCode.RULE_NOT_FOUND);
        }
        record State(boolean active, LocalDate to) {
        }
        State st = switch (rule) {
            case ChargeRule r -> new State(r.isActive(), r.getEffectiveTo());
            case WeightDeductionRule r -> new State(r.isActive(), r.getEffectiveTo());
            case RoundingRule r -> new State(r.isActive(), r.getEffectiveTo());
            default -> throw new IllegalArgumentException(rule.getClass().getName());
        };
        if (!st.active() || st.to() != null && from.isAfter(st.to())) {
            throw ApiException.of(MandiErrorCode.RULE_ENDED);
        }
        return rule;
    }

    /**
     * Ends a rule that is followed (or stopped) from {@code nextFrom}: closes it the day before,
     * or replaces it when it starts on that very day. Returns the audit "after" of the old rule.
     */
    static Map<String, Object> end(LocalDate ruleFrom, LocalDate nextFrom,
                                   Consumer<Boolean> setActive,
                                   Consumer<LocalDate> setEffectiveTo) {
        Map<String, Object> after = new LinkedHashMap<>();
        switch (RuleDates.succession(ruleFrom, nextFrom)) {
            case BEFORE_START -> throw ApiException.of(MandiErrorCode.RULE_DATE_BEFORE_START);
            case REPLACE -> {
                setActive.accept(false);
                after.put("isActive", false);
            }
            case CLOSE -> {
                LocalDate last = RuleDates.lastDayBefore(nextFrom);
                setEffectiveTo.accept(last);
                after.put("effectiveTo", last.toString());
            }
        }
        return after;
    }

    static Map<String, Object> openState() {
        return state(null);
    }

    /** The audit "before" of an active rule ending on {@code to} (null: open-ended). */
    static Map<String, Object> state(LocalDate to) {
        Map<String, Object> before = new LinkedHashMap<>();
        before.put("effectiveTo", to == null ? null : to.toString());
        before.put("isActive", true);
        return before;
    }

    private static boolean sameTerms(ChargeRule a, ChargeRule b) {
        return Objects.equals(a.getCropId(), b.getCropId()) && a.getNameEn().equals(b.getNameEn())
                && Objects.equals(a.getNameHi(), b.getNameHi()) && Objects.equals(a.getDescription(), b.getDescription())
                && a.getBasis() == b.getBasis() && a.getRate().compareTo(b.getRate()) == 0
                && a.getTreatment() == b.getTreatment() && Objects.equals(a.getExpenseCategoryId(), b.getExpenseCategoryId())
                && a.isAutoApply() == b.isAutoApply();
    }

    private static Map<String, Object> chargeTerms(ChargeRule r, ChargeRule replaces) {
        Map<String, Object> terms = new LinkedHashMap<>();
        terms.put("appliesTo", r.getAppliesTo().name());
        terms.put("nameEn", r.getNameEn());
        terms.put("nameHi", r.getNameHi());
        terms.put("crop", r.getCropId());
        terms.put("basis", r.getBasis().name());
        terms.put("rate", r.getRate().toPlainString());
        terms.put("treatment", r.getTreatment().name());
        terms.put("expenseCategory", r.getExpenseCategoryId());
        terms.put("autoApply", r.isAutoApply());
        terms.put("effectiveFrom", r.getEffectiveFrom().toString());
        if (replaces != null) {
            terms.put("replaces", replaces.getPublicId().toString());
        }
        return terms;
    }

    static boolean treatmentFits(ChargeAppliesTo appliesTo, ChargeTreatment treatment) {
        return switch (appliesTo) {
            case PURCHASE -> treatment == ChargeTreatment.DEDUCT_FROM_FARMER || treatment == ChargeTreatment.FIRM_PAYS;
            case SALE -> treatment == ChargeTreatment.DEDUCT_FROM_INVOICE || treatment == ChargeTreatment.FIRM_PAYS
                    || treatment == ChargeTreatment.OTHER_PARTY;
        };
    }

    private static String name(String nameEn, List<FieldViolation> violations) {
        if (nameEn == null || nameEn.isBlank()) {
            violations.add(new FieldViolation("nameEn", FieldErrorCode.REQUIRED, "Enter the charge name."));
            return null;
        }
        return nameEn.strip().replaceAll("\\s+", " ");
    }

    private static void rate(ChargeBasis basis, BigDecimal rate, List<FieldViolation> violations) {
        if (basis == null) {
            violations.add(new FieldViolation("basis", FieldErrorCode.REQUIRED, "Choose how the charge is calculated."));
        }
        if (rate == null) {
            violations.add(new FieldViolation("rate", FieldErrorCode.REQUIRED, "Enter the rate."));
        } else if (rate.signum() < 0 || rate.compareTo(MAX_RATE) >= 0 || decimals(rate) > 4
                || basis == ChargeBasis.PERCENT && rate.compareTo(HUNDRED) > 0) {
            violations.add(new FieldViolation("rate", FieldErrorCode.OUT_OF_RANGE,
                    "The rate is 0 or more, with up to 4 decimals; a percentage is at most 100."));
        }
    }

    private static int decimals(BigDecimal value) {
        return Math.max(0, value.stripTrailingZeros().scale());
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
