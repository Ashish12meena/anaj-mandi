package com.mandi.infrastructure.persistence;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.mandi.application.port.out.StandardSettingsRepositoryPort;
import com.mandi.domain.entity.masters.StandardChargeRule;
import com.mandi.domain.entity.masters.StandardCropDefault;
import com.mandi.domain.entity.masters.StandardRoundingRule;
import com.mandi.domain.entity.masters.StandardWeightDeductionRule;
import com.mandi.infrastructure.persistence.jpa.StandardChargeRuleCommandRepository;
import com.mandi.infrastructure.persistence.jpa.StandardChargeRuleQueryRepository;
import com.mandi.infrastructure.persistence.jpa.StandardCropDefaultCommandRepository;
import com.mandi.infrastructure.persistence.jpa.StandardCropDefaultQueryRepository;
import com.mandi.infrastructure.persistence.jpa.StandardRoundingRuleCommandRepository;
import com.mandi.infrastructure.persistence.jpa.StandardRoundingRuleQueryRepository;
import com.mandi.infrastructure.persistence.jpa.StandardWeightDeductionRuleCommandRepository;
import com.mandi.infrastructure.persistence.jpa.StandardWeightDeductionRuleQueryRepository;

@Component
class StandardSettingsRepositoryAdapter implements StandardSettingsRepositoryPort {

    private final StandardChargeRuleQueryRepository chargeQuery;
    private final StandardChargeRuleCommandRepository charges;
    private final StandardWeightDeductionRuleQueryRepository weightQuery;
    private final StandardWeightDeductionRuleCommandRepository weights;
    private final StandardRoundingRuleQueryRepository roundingQuery;
    private final StandardRoundingRuleCommandRepository roundings;
    private final StandardCropDefaultQueryRepository bagQuery;
    private final StandardCropDefaultCommandRepository bags;

    StandardSettingsRepositoryAdapter(StandardChargeRuleQueryRepository chargeQuery, StandardChargeRuleCommandRepository charges,
                                      StandardWeightDeductionRuleQueryRepository weightQuery,
                                      StandardWeightDeductionRuleCommandRepository weights,
                                      StandardRoundingRuleQueryRepository roundingQuery, StandardRoundingRuleCommandRepository roundings,
                                      StandardCropDefaultQueryRepository bagQuery, StandardCropDefaultCommandRepository bags) {
        this.chargeQuery = chargeQuery;
        this.charges = charges;
        this.weightQuery = weightQuery;
        this.weights = weights;
        this.roundingQuery = roundingQuery;
        this.roundings = roundings;
        this.bagQuery = bagQuery;
        this.bags = bags;
    }

    @Override
    public Optional<StandardChargeRule> findChargeRule(long mandiId, UUID ruleId) {
        return chargeQuery.findByMandiIdAndPublicIdAndIsActiveTrue(mandiId, Objects.requireNonNull(ruleId, "ruleId"));
    }

    @Override
    public Optional<StandardWeightDeductionRule> findWeightRule(long mandiId, UUID ruleId) {
        return weightQuery.findByMandiIdAndPublicIdAndIsActiveTrue(mandiId, Objects.requireNonNull(ruleId, "ruleId"));
    }

    @Override
    public Optional<StandardRoundingRule> findRoundingRule(long mandiId, UUID ruleId) {
        return roundingQuery.findByMandiIdAndPublicIdAndIsActiveTrue(mandiId, Objects.requireNonNull(ruleId, "ruleId"));
    }

    @Override
    public Optional<StandardCropDefault> findBagWeight(long mandiId, UUID ruleId) {
        return bagQuery.findByMandiIdAndPublicIdAndIsActiveTrue(mandiId, Objects.requireNonNull(ruleId, "ruleId"));
    }

    @Override
    public StandardChargeRule save(StandardChargeRule rule) {
        return charges.saveAndFlush(rule);
    }

    @Override
    public StandardWeightDeductionRule save(StandardWeightDeductionRule rule) {
        return weights.saveAndFlush(rule);
    }

    @Override
    public StandardRoundingRule save(StandardRoundingRule rule) {
        return roundings.saveAndFlush(rule);
    }

    @Override
    public StandardCropDefault save(StandardCropDefault rule) {
        return bags.saveAndFlush(rule);
    }
}
