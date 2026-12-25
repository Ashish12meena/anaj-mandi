package com.mandi.application.port.out;

import java.util.Optional;
import java.util.UUID;

import com.mandi.domain.entity.masters.StandardChargeRule;
import com.mandi.domain.entity.masters.StandardCropDefault;
import com.mandi.domain.entity.masters.StandardRoundingRule;
import com.mandi.domain.entity.masters.StandardWeightDeductionRule;

/**
 * Writes a supported mandi's standard settings (platform administrator only; db/migration/V1_03__masters.sql).
 * Reads of the active rows are on {@link MandiRepositoryPort}. The finders return active rows only.
 */
public interface StandardSettingsRepositoryPort {

    Optional<StandardChargeRule> findChargeRule(long mandiId, UUID ruleId);

    Optional<StandardWeightDeductionRule> findWeightRule(long mandiId, UUID ruleId);

    Optional<StandardRoundingRule> findRoundingRule(long mandiId, UUID ruleId);

    Optional<StandardCropDefault> findBagWeight(long mandiId, UUID ruleId);

    StandardChargeRule save(StandardChargeRule rule);

    StandardWeightDeductionRule save(StandardWeightDeductionRule rule);

    StandardRoundingRule save(StandardRoundingRule rule);

    StandardCropDefault save(StandardCropDefault rule);
}
