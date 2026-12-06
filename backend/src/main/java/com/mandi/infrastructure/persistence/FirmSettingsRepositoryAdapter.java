package com.mandi.infrastructure.persistence;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.mandi.application.port.out.FirmSettingsRepositoryPort;
import com.mandi.domain.entity.settings.ChargeRule;
import com.mandi.domain.entity.settings.FirmMandi;
import com.mandi.domain.entity.settings.MandiCropDefault;
import com.mandi.domain.entity.settings.RoundingRule;
import com.mandi.domain.entity.settings.WeightDeductionRule;
import com.mandi.infrastructure.persistence.jpa.ChargeRuleCommandRepository;
import com.mandi.infrastructure.persistence.jpa.FirmMandiCommandRepository;
import com.mandi.infrastructure.persistence.jpa.MandiCropDefaultCommandRepository;
import com.mandi.infrastructure.persistence.jpa.RoundingRuleCommandRepository;
import com.mandi.infrastructure.persistence.jpa.WeightDeductionRuleCommandRepository;

@Component
class FirmSettingsRepositoryAdapter implements FirmSettingsRepositoryPort {

    private final FirmMandiCommandRepository firmMandis;
    private final ChargeRuleCommandRepository chargeRules;
    private final WeightDeductionRuleCommandRepository weightDeductionRules;
    private final RoundingRuleCommandRepository roundingRules;
    private final MandiCropDefaultCommandRepository cropDefaults;

    FirmSettingsRepositoryAdapter(FirmMandiCommandRepository firmMandis, ChargeRuleCommandRepository chargeRules,
                                  WeightDeductionRuleCommandRepository weightDeductionRules,
                                  RoundingRuleCommandRepository roundingRules,
                                  MandiCropDefaultCommandRepository cropDefaults) {
        this.firmMandis = firmMandis;
        this.chargeRules = chargeRules;
        this.weightDeductionRules = weightDeductionRules;
        this.roundingRules = roundingRules;
        this.cropDefaults = cropDefaults;
    }

    @Override
    public FirmMandi saveFirmMandi(FirmMandi firmMandi) {
        Objects.requireNonNull(firmMandi.getFirmId(), "firmId");
        return firmMandis.save(firmMandi);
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
        roundingRules.saveAll(rules);
    }

    @Override
    public void saveMandiCropDefaults(List<MandiCropDefault> defaults) {
        defaults.forEach(d -> Objects.requireNonNull(d.getFirmId(), "firmId"));
        cropDefaults.saveAll(defaults);
    }
}
