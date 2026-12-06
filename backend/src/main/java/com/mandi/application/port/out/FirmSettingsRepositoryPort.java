package com.mandi.application.port.out;

import java.util.List;

import com.mandi.domain.entity.settings.ChargeRule;
import com.mandi.domain.entity.settings.FirmMandi;
import com.mandi.domain.entity.settings.MandiCropDefault;
import com.mandi.domain.entity.settings.RoundingRule;
import com.mandi.domain.entity.settings.WeightDeductionRule;

/** A firm's own mandi settings (sql/v1/06_settings.sql). */
public interface FirmSettingsRepositoryPort {

    FirmMandi saveFirmMandi(FirmMandi firmMandi);

    void saveChargeRules(List<ChargeRule> rules);

    void saveWeightDeductionRules(List<WeightDeductionRule> rules);

    void saveRoundingRules(List<RoundingRule> rules);

    void saveMandiCropDefaults(List<MandiCropDefault> defaults);
}
