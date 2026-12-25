package com.mandi.infrastructure.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import com.mandi.application.port.out.FirmMandiView;
import com.mandi.application.port.out.FirmSettingsRepositoryPort;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.settings.ChargeRule;
import com.mandi.domain.entity.settings.FirmMandi;
import com.mandi.domain.entity.settings.MandiCropDefault;
import com.mandi.domain.entity.settings.RoundingRule;
import com.mandi.domain.entity.settings.WeightDeductionRule;
import com.mandi.infrastructure.persistence.jpa.ChargeRuleCommandRepository;
import com.mandi.infrastructure.persistence.jpa.ChargeRuleQueryRepository;
import com.mandi.infrastructure.persistence.jpa.FirmMandiCommandRepository;
import com.mandi.infrastructure.persistence.jpa.FirmMandiQueryRepository;
import com.mandi.infrastructure.persistence.jpa.MandiCropDefaultCommandRepository;
import com.mandi.infrastructure.persistence.jpa.MandiCropDefaultQueryRepository;
import com.mandi.infrastructure.persistence.jpa.RoundingRuleCommandRepository;
import com.mandi.infrastructure.persistence.jpa.RoundingRuleQueryRepository;
import com.mandi.infrastructure.persistence.jpa.WeightDeductionRuleCommandRepository;
import com.mandi.infrastructure.persistence.jpa.WeightDeductionRuleQueryRepository;

@Component
class FirmSettingsRepositoryAdapter implements FirmSettingsRepositoryPort {

    /** Unique (firm_id, mandi_id) on firm_mandis. */
    private static final String FIRM_MANDI_UNIQUE = "firm_mandis_uq";
    /** The exclusion constraints in V1_06__settings.sql: one active rule per target / crop per date. */
    private static final String NO_OVERLAP = "_no_overlap_ex";

    private final FirmMandiCommandRepository firmMandis;
    private final ChargeRuleCommandRepository chargeRules;
    private final WeightDeductionRuleCommandRepository weightDeductionRules;
    private final RoundingRuleCommandRepository roundingRules;
    private final MandiCropDefaultCommandRepository cropDefaults;
    private final FirmMandiQueryRepository firmMandiQuery;
    private final ChargeRuleQueryRepository chargeRuleQuery;
    private final WeightDeductionRuleQueryRepository weightDeductionRuleQuery;
    private final RoundingRuleQueryRepository roundingRuleQuery;
    private final MandiCropDefaultQueryRepository cropDefaultQuery;

    FirmSettingsRepositoryAdapter(FirmMandiCommandRepository firmMandis, ChargeRuleCommandRepository chargeRules,
                                  WeightDeductionRuleCommandRepository weightDeductionRules,
                                  RoundingRuleCommandRepository roundingRules,
                                  MandiCropDefaultCommandRepository cropDefaults,
                                  FirmMandiQueryRepository firmMandiQuery,
                                  ChargeRuleQueryRepository chargeRuleQuery,
                                  WeightDeductionRuleQueryRepository weightDeductionRuleQuery,
                                  RoundingRuleQueryRepository roundingRuleQuery,
                                  MandiCropDefaultQueryRepository cropDefaultQuery) {
        this.firmMandis = firmMandis;
        this.chargeRules = chargeRules;
        this.weightDeductionRules = weightDeductionRules;
        this.roundingRules = roundingRules;
        this.cropDefaults = cropDefaults;
        this.firmMandiQuery = firmMandiQuery;
        this.chargeRuleQuery = chargeRuleQuery;
        this.weightDeductionRuleQuery = weightDeductionRuleQuery;
        this.roundingRuleQuery = roundingRuleQuery;
        this.cropDefaultQuery = cropDefaultQuery;
    }

    @Override
    public FirmMandi saveFirmMandi(FirmMandi firmMandi) {
        Objects.requireNonNull(firmMandi.getFirmId(), "firmId");
        return translated(() -> firmMandis.saveAndFlush(firmMandi));
    }

    @Override
    public void saveChargeRules(List<ChargeRule> rules) {
        rules.forEach(r -> Objects.requireNonNull(r.getFirmId(), "firmId"));
        chargeRules.saveAll(rules);
    }

    @Override
    public void saveWeightDeductionRules(List<WeightDeductionRule> rules) {
        rules.forEach(r -> Objects.requireNonNull(r.getFirmId(), "firmId"));
        weightDeductionRules.saveAll(rules);
    }

    @Override
    public void saveRoundingRules(List<RoundingRule> rules) {
        rules.forEach(r -> Objects.requireNonNull(r.getFirmId(), "firmId"));
        translated(() -> roundingRules.saveAllAndFlush(rules));
    }

    @Override
    public void saveMandiCropDefaults(List<MandiCropDefault> defaults) {
        defaults.forEach(d -> Objects.requireNonNull(d.getFirmId(), "firmId"));
        translated(() -> cropDefaults.saveAllAndFlush(defaults));
    }

    @Override
    public List<FirmMandiView> findActiveFirmMandis(long firmId) {
        return firmMandiQuery.findActive(firmId);
    }

    @Override
    public void makeDefaultFirmMandi(long firmId, long firmMandiId, long actorUserId, Instant at) {
        firmMandis.clearOtherDefaults(firmId, firmMandiId, actorUserId, at);
        firmMandis.markDefault(firmId, firmMandiId, actorUserId, at);
    }

    @Override
    public List<FirmMandi> findFirmMandis(long firmId) {
        return firmMandiQuery.findByFirmIdOrderByIdAsc(firmId);
    }

    @Override
    public Optional<FirmMandi> findFirmMandi(long firmId, long mandiId) {
        return firmMandiQuery.findByFirmIdAndMandiIdAndIsActiveTrue(firmId, mandiId);
    }

    @Override
    public Optional<FirmMandi> lockFirmMandi(long firmId, long mandiId) {
        return firmMandiQuery.lockActive(firmId, mandiId);
    }

    @Override
    public List<ChargeRule> findChargeRules(long firmMandiId) {
        return chargeRuleQuery.findByFirmMandiIdOrderByAppliesToAscSortOrderAscEffectiveFromAscIdAsc(firmMandiId);
    }

    @Override
    public Optional<ChargeRule> findChargeRule(long firmMandiId, UUID publicId) {
        return chargeRuleQuery.findByFirmMandiIdAndPublicId(firmMandiId, publicId);
    }

    @Override
    public ChargeRule saveChargeRule(ChargeRule rule) {
        Objects.requireNonNull(rule.getFirmId(), "firmId");
        return translated(() -> chargeRules.saveAndFlush(rule));
    }

    @Override
    public List<WeightDeductionRule> findWeightDeductionRules(long firmMandiId) {
        return weightDeductionRuleQuery.findByFirmMandiIdOrderByEffectiveFromAscIdAsc(firmMandiId);
    }

    @Override
    public Optional<WeightDeductionRule> findWeightDeductionRule(long firmMandiId, UUID publicId) {
        return weightDeductionRuleQuery.findByFirmMandiIdAndPublicId(firmMandiId, publicId);
    }

    @Override
    public WeightDeductionRule saveWeightDeductionRule(WeightDeductionRule rule) {
        Objects.requireNonNull(rule.getFirmId(), "firmId");
        return translated(() -> weightDeductionRules.saveAndFlush(rule));
    }

    @Override
    public List<RoundingRule> findRoundingRules(long firmMandiId) {
        return roundingRuleQuery.findByFirmMandiIdOrderByTargetAscEffectiveFromAscIdAsc(firmMandiId);
    }

    @Override
    public Optional<RoundingRule> findRoundingRule(long firmMandiId, UUID publicId) {
        return roundingRuleQuery.findByFirmMandiIdAndPublicId(firmMandiId, publicId);
    }

    @Override
    public RoundingRule saveRoundingRule(RoundingRule rule) {
        Objects.requireNonNull(rule.getFirmId(), "firmId");
        return translated(() -> roundingRules.saveAndFlush(rule));
    }

    @Override
    public List<MandiCropDefault> findBagWeights(long firmMandiId) {
        return cropDefaultQuery.findByFirmMandiIdOrderByCropIdAscEffectiveFromAscIdAsc(firmMandiId);
    }

    @Override
    public Optional<MandiCropDefault> findBagWeight(long firmMandiId, UUID publicId) {
        return cropDefaultQuery.findByFirmMandiIdAndPublicId(firmMandiId, publicId);
    }

    @Override
    public MandiCropDefault saveBagWeight(MandiCropDefault bagWeight) {
        Objects.requireNonNull(bagWeight.getFirmId(), "firmId");
        return translated(() -> cropDefaults.saveAndFlush(bagWeight));
    }

    /** Runs a flushing save and turns the settings constraints a user can hit into their error codes. */
    private static <T> T translated(Supplier<T> save) {
        try {
            return save.get();
        } catch (DataIntegrityViolationException e) {
            String message = String.valueOf(e.getMostSpecificCause().getMessage());
            if (message.contains(FIRM_MANDI_UNIQUE)) {
                throw ApiException.of(MandiErrorCode.MANDI_ALREADY_ADDED);
            }
            if (message.contains(NO_OVERLAP)) {
                throw ApiException.of(MandiErrorCode.RULE_OVERLAP);
            }
            throw e;
        }
    }
}
