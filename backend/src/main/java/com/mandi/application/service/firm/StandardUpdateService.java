package com.mandi.application.service.firm;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Consumer;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.ApplyStandardUpdateUseCase;
import com.mandi.application.port.in.GetStandardUpdateUseCase;
import com.mandi.application.port.in.dto.ApplyStandardUpdateCommand;
import com.mandi.application.port.in.dto.BagWeightChangeResult;
import com.mandi.application.port.in.dto.BagWeightRuleResult;
import com.mandi.application.port.in.dto.ChargeChangeResult;
import com.mandi.application.port.in.dto.ChargeRuleResult;
import com.mandi.application.port.in.dto.MandiRulesResult;
import com.mandi.application.port.in.dto.RoundingRuleChangeResult;
import com.mandi.application.port.in.dto.RoundingRuleResult;
import com.mandi.application.port.in.dto.StandardUpdateQuery;
import com.mandi.application.port.in.dto.StandardUpdateResult;
import com.mandi.application.port.in.dto.WeightRuleChangeResult;
import com.mandi.application.port.in.dto.WeightRuleResult;
import com.mandi.application.port.out.FirmSettingsRepositoryPort;
import com.mandi.application.port.out.MandiRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.masters.Mandi;
import com.mandi.domain.entity.masters.StandardChargeRule;
import com.mandi.domain.entity.masters.StandardCropDefault;
import com.mandi.domain.entity.masters.StandardRoundingRule;
import com.mandi.domain.entity.masters.StandardWeightDeductionRule;
import com.mandi.domain.entity.settings.ChargeRule;
import com.mandi.domain.entity.settings.FirmMandi;
import com.mandi.domain.entity.settings.MandiCropDefault;
import com.mandi.domain.entity.settings.RoundingRule;
import com.mandi.domain.entity.settings.WeightDeductionRule;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.ExpenseCategoryKey;
import com.mandi.domain.enums.MembershipRole;

/**
 * "Updated standard charges available" (PRD 5.1; Data Model 5.8, 12.6). The platform publishes
 * a new version of a mandi's standard settings; firms are never changed automatically. The owner
 * reviews the difference and applies it from a date after the lock date.
 *
 * <p>Each standard rule changed since the firm's applied version is matched with the firm's
 * current rule: the rule copied from it (charges and weight deductions), the rule for the same
 * target (rounding: one per target) or for the same crop (bag weights). The firm rule ends the
 * day before the chosen date and a copy of the standard rule starts on it; a standard rule the
 * platform removed only ends the firm's copy. Rules the firm added itself are never touched,
 * and a firm rule already equal to the standard is left as it is.
 */
@Service
class StandardUpdateService implements GetStandardUpdateUseCase, ApplyStandardUpdateUseCase {

    private final FirmSettingsRepositoryPort settings;
    private final MandiRepositoryPort mandis;
    private final FirmAccess access;
    private final MandiSettingsAccess mandiAccess;
    private final StandardSettingsCopy copy;
    private final AuditRecorder audit;

    StandardUpdateService(FirmSettingsRepositoryPort settings, MandiRepositoryPort mandis, FirmAccess access,
                          MandiSettingsAccess mandiAccess, StandardSettingsCopy copy, AuditRecorder audit) {
        this.settings = settings;
        this.mandis = mandis;
        this.access = access;
        this.mandiAccess = mandiAccess;
        this.copy = copy;
        this.audit = audit;
    }

    /** Pairs of (firm rule now, standard rule to copy); either may be null. */
    private record Plan(List<Change<ChargeRule>> charges, List<Change<WeightDeductionRule>> weights,
                        List<Change<RoundingRule>> roundings, List<Change<MandiCropDefault>> bagWeights) {

        int size() {
            return charges.size() + weights.size() + roundings.size() + bagWeights.size();
        }
    }

    private record Change<T>(T current, T standard) {
    }

    @Override
    @Transactional(readOnly = true)
    public StandardUpdateResult get(StandardUpdateQuery query) {
        access.requireOwner(query.firmId(), query.actorUserId());
        FirmMandi firmMandi = mandiAccess.firmMandi(query.firmId(), query.mandiId());
        Mandi mandi = mandi(firmMandi);
        Plan plan = plan(query.firmId(), firmMandi, mandi, null, null);

        Set<Long> cropIds = new HashSet<>();
        plan.charges().forEach(c -> both(c, r -> cropIds.add(r.getCropId())));
        plan.weights().forEach(c -> both(c, r -> cropIds.add(r.getCropId())));
        plan.bagWeights().forEach(c -> both(c, r -> cropIds.add(r.getCropId())));
        MandiSettingsAccess.Names names = mandiAccess.names(cropIds, mandiAccess.categories(query.firmId()));

        return new StandardUpdateResult(mandi.getPublicId(), mandi.getStandardSettingsVersion(),
                firmMandi.getAppliedStandardVersion(),
                mandi.getStandardSettingsVersion() > firmMandi.getAppliedStandardVersion() ? mandi.getStandardSettingsPublishedAt() : null,
                plan.charges().stream().map(c -> new ChargeChangeResult(
                        c.current() == null ? null : names.charge(c.current()),
                        c.standard() == null ? null : standardSide(names.charge(c.standard())))).toList(),
                plan.weights().stream().map(c -> new WeightRuleChangeResult(
                        c.current() == null ? null : names.weight(c.current()),
                        c.standard() == null ? null : standardSide(names.weight(c.standard())))).toList(),
                plan.roundings().stream().map(c -> new RoundingRuleChangeResult(
                        c.current() == null ? null : MandiSettingsAccess.Names.rounding(c.current()),
                        c.standard() == null ? null : standardSide(MandiSettingsAccess.Names.rounding(c.standard())))).toList(),
                plan.bagWeights().stream().map(c -> new BagWeightChangeResult(
                        c.current() == null ? null : names.bagWeight(c.current()),
                        c.standard() == null ? null : standardSide(names.bagWeight(c.standard())))).toList());
    }

    @Override
    @Transactional
    public MandiRulesResult apply(ApplyStandardUpdateCommand command) {
        Long firmId = command.firmId();
        Long actor = command.actorUserId();
        FirmMandi firmMandi = mandiAccess.lockForOwner(firmId, actor, command.mandiId());
        Mandi mandi = mandi(firmMandi);
        int from = firmMandi.getAppliedStandardVersion();
        int to = mandi.getStandardSettingsVersion();
        if (to <= from) {
            throw ApiException.of(MandiErrorCode.NO_STANDARD_UPDATE);
        }
        LocalDate date = mandiAccess.openDate(firmId, command.effectiveFrom(), "effectiveFrom");
        Plan plan = plan(firmId, firmMandi, mandi, date, actor);

        // End every firm rule first, then add the copies: the overlap checks see the closed rules.
        for (Change<ChargeRule> c : plan.charges()) {
            if (c.current() != null) {
                MandiRuleService.end(c.current().getEffectiveFrom(), date, c.current()::setActive, c.current()::setEffectiveTo);
                c.current().setUpdatedBy(actor);
                settings.saveChargeRule(c.current());
            }
        }
        for (Change<WeightDeductionRule> c : plan.weights()) {
            if (c.current() != null) {
                MandiRuleService.end(c.current().getEffectiveFrom(), date, c.current()::setActive, c.current()::setEffectiveTo);
                c.current().setUpdatedBy(actor);
                settings.saveWeightDeductionRule(c.current());
            }
        }
        for (Change<RoundingRule> c : plan.roundings()) {
            if (c.current() != null) {
                MandiRuleService.end(c.current().getEffectiveFrom(), date, c.current()::setActive, c.current()::setEffectiveTo);
                c.current().setUpdatedBy(actor);
                settings.saveRoundingRule(c.current());
            }
        }
        for (Change<MandiCropDefault> c : plan.bagWeights()) {
            if (c.current() != null) {
                MandiRuleService.end(c.current().getEffectiveFrom(), date, c.current()::setActive, c.current()::setEffectiveTo);
                c.current().setUpdatedBy(actor);
                settings.saveBagWeight(c.current());
            }
        }
        plan.charges().stream().map(Change::standard).filter(Objects::nonNull).forEach(settings::saveChargeRule);
        plan.weights().stream().map(Change::standard).filter(Objects::nonNull).forEach(settings::saveWeightDeductionRule);
        plan.roundings().stream().map(Change::standard).filter(Objects::nonNull).forEach(settings::saveRoundingRule);
        plan.bagWeights().stream().map(Change::standard).filter(Objects::nonNull).forEach(settings::saveBagWeight);

        firmMandi.setAppliedStandardVersion(to);
        firmMandi.setUpdatedBy(actor);
        settings.saveFirmMandi(firmMandi);
        if (plan.size() > 0) {
            mandiAccess.settingsChanged(firmId);
        }
        Map<String, Object> before = new LinkedHashMap<>();
        before.put("appliedStandardVersion", from);
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("appliedStandardVersion", to);
        after.put("effectiveFrom", date.toString());
        after.put("chargeRules", plan.charges().size());
        after.put("weightDeductionRules", plan.weights().size());
        after.put("roundingRules", plan.roundings().size());
        after.put("bagWeights", plan.bagWeights().size());
        audit.record(firmId, actor, "firm_mandi", firmMandi.getId(), AuditAction.APPLY_STANDARD, before, after, null);
        return mandiAccess.rules(firmId, MembershipRole.OWNER, firmMandi);
    }

    /**
     * What applying the update changes. {@code from} and {@code actor} are null for a preview:
     * the standard copies are then never saved.
     */
    private Plan plan(Long firmId, FirmMandi firmMandi, Mandi mandi, LocalDate from, Long actor) {
        int applied = firmMandi.getAppliedStandardVersion();
        long mandiId = mandi.getId();
        Long fm = firmMandi.getId();
        Map<ExpenseCategoryKey, Long> categories = copy.categoryIds(firmId);

        List<ChargeRule> firmCharges = settings.findChargeRules(fm).stream().filter(StandardUpdateService::open).toList();
        List<Change<ChargeRule>> charges = new ArrayList<>();
        for (StandardChargeRule s : mandis.findChargeRulesChangedAfter(mandiId, applied)) {
            ChargeRule current = firmCharges.stream().filter(r -> s.getId().equals(r.getSourceStandardRuleId())).findFirst().orElse(null);
            ChargeRule standard = s.isActive() ? copy.charge(s, firmId, fm, from, actor, categories) : null;
            if (differs(current, standard, StandardUpdateService::sameCharge)) {
                charges.add(new Change<>(current, standard));
            }
        }

        List<WeightDeductionRule> firmWeights = settings.findWeightDeductionRules(fm).stream().filter(StandardUpdateService::open).toList();
        List<Change<WeightDeductionRule>> weights = new ArrayList<>();
        for (StandardWeightDeductionRule s : mandis.findWeightDeductionRulesChangedAfter(mandiId, applied)) {
            WeightDeductionRule current = firmWeights.stream().filter(r -> s.getId().equals(r.getSourceStandardRuleId())).findFirst().orElse(null);
            WeightDeductionRule standard = s.isActive() ? copy.weightDeduction(s, firmId, fm, from, actor) : null;
            if (differs(current, standard, (a, b) -> Objects.equals(a.getCropId(), b.getCropId())
                    && a.getBasis() == b.getBasis() && a.getValue().compareTo(b.getValue()) == 0)) {
                weights.add(new Change<>(current, standard));
            }
        }

        List<RoundingRule> firmRoundings = settings.findRoundingRules(fm).stream().filter(StandardUpdateService::open).toList();
        List<Change<RoundingRule>> roundings = new ArrayList<>();
        for (StandardRoundingRule s : mandis.findRoundingRulesChangedAfter(mandiId, applied)) {
            // One rule per target: an added or changed standard rule replaces whatever rule the target has now.
            RoundingRule current = firmRoundings.stream().filter(r -> s.isActive()
                    ? r.getTarget() == s.getTarget() : s.getId().equals(r.getSourceStandardRuleId())).findFirst().orElse(null);
            RoundingRule standard = s.isActive() ? copy.rounding(s, firmId, fm, from, actor) : null;
            if (differs(current, standard, (a, b) -> a.getMode() == b.getMode() && a.getPrecision().compareTo(b.getPrecision()) == 0)) {
                roundings.add(new Change<>(current, standard));
            }
        }

        List<MandiCropDefault> firmBags = settings.findBagWeights(fm).stream().filter(StandardUpdateService::open).toList();
        List<Change<MandiCropDefault>> bagWeights = new ArrayList<>();
        for (StandardCropDefault s : mandis.findCropDefaultsChangedAfter(mandiId, applied)) {
            // One bag weight per crop, the same way.
            MandiCropDefault current = firmBags.stream().filter(r -> s.isActive()
                    ? r.getCropId().equals(s.getCropId()) : s.getId().equals(r.getSourceStandardRuleId())).findFirst().orElse(null);
            MandiCropDefault standard = s.isActive() ? copy.bagWeight(s, firmId, fm, from, actor) : null;
            if (differs(current, standard, (a, b) -> a.getBagWeightKg().compareTo(b.getBagWeightKg()) == 0)) {
                bagWeights.add(new Change<>(current, standard));
            }
        }
        return new Plan(charges, weights, roundings, bagWeights);
    }

    private Mandi mandi(FirmMandi firmMandi) {
        return mandis.findAllById(List.of(firmMandi.getMandiId())).getFirst();
    }

    /** A change worth showing: something to add, something to end, or different terms. */
    private static <T> boolean differs(T current, T standard, BiPredicate<T, T> same) {
        if (current == null || standard == null) {
            return current != null || standard != null;
        }
        return !same.test(current, standard);
    }

    private static <T> void both(Change<T> change, Consumer<T> action) {
        if (change.current() != null) {
            action.accept(change.current());
        }
        if (change.standard() != null) {
            action.accept(change.standard());
        }
    }

    private static boolean open(Object rule) {
        return switch (rule) {
            case ChargeRule r -> r.isActive() && r.getEffectiveTo() == null;
            case WeightDeductionRule r -> r.isActive() && r.getEffectiveTo() == null;
            case RoundingRule r -> r.isActive() && r.getEffectiveTo() == null;
            case MandiCropDefault r -> r.isActive() && r.getEffectiveTo() == null;
            default -> false;
        };
    }

    private static boolean sameCharge(ChargeRule a, ChargeRule b) {
        return Objects.equals(a.getCropId(), b.getCropId()) && a.getAppliesTo() == b.getAppliesTo()
                && a.getNameEn().equals(b.getNameEn()) && Objects.equals(a.getNameHi(), b.getNameHi())
                && a.getBasis() == b.getBasis() && a.getRate().compareTo(b.getRate()) == 0
                && a.getTreatment() == b.getTreatment() && Objects.equals(a.getExpenseCategoryId(), b.getExpenseCategoryId())
                && a.isAutoApply() == b.isAutoApply();
    }

    // The standard side of a preview is not a firm rule yet: no id, no dates.

    private static ChargeRuleResult standardSide(ChargeRuleResult r) {
        return new ChargeRuleResult(null, r.appliesTo(), r.crop(), r.nameEn(), r.nameHi(), r.description(), r.basis(), r.rate(),
                r.treatment(), r.expenseCategoryId(), r.autoApply(), r.sortOrder(), null, null, true, true);
    }

    private static WeightRuleResult standardSide(WeightRuleResult r) {
        return new WeightRuleResult(null, r.crop(), r.basis(), r.value(), null, null, true, true);
    }

    private static RoundingRuleResult standardSide(RoundingRuleResult r) {
        return new RoundingRuleResult(null, r.target(), r.precision(), r.mode(), null, null, true, true);
    }

    private static BagWeightRuleResult standardSide(BagWeightRuleResult r) {
        return new BagWeightRuleResult(null, r.crop(), r.bagWeightKg(), null, null, true, true);
    }
}
