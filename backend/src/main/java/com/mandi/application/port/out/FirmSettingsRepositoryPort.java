package com.mandi.application.port.out;

import java.time.Instant;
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

    /** The firm's active mandis, the default first, then by name. */
    List<FirmMandiView> findActiveFirmMandis(long firmId);

    /**
     * Makes this firm mandi the firm's only default mandi. Runs as bulk updates: entities read
     * earlier in the transaction are flushed first and detached afterwards, so read again.
     */
    void makeDefaultFirmMandi(long firmId, long firmMandiId, long actorUserId, Instant at);
}
