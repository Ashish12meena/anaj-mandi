package com.mandi.application.port.out;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mandi.domain.entity.settings.ChargeRule;
import com.mandi.domain.entity.settings.FirmMandi;
import com.mandi.domain.entity.settings.MandiCropDefault;
import com.mandi.domain.entity.settings.RoundingRule;
import com.mandi.domain.entity.settings.WeightDeductionRule;

/**
 * A firm's own mandi settings (db/migration/V1_06__settings.sql).
 *
 * <p>Single saves flush at once, so a database rule fails at the save: a second firm_mandis row
 * for the same mandi throws MANDI_ALREADY_ADDED, and two active rounding rules (same target) or
 * bag weights (same crop) on the same date throw RULE_OVERLAP.
 */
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

    /** All of the firm's mandi rows, active or not (oldest first). */
    List<FirmMandi> findFirmMandis(long firmId);

    /** The firm's active row for this mandi. */
    Optional<FirmMandi> findFirmMandi(long firmId, long mandiId);

    /**
     * The same row, locked until the transaction ends: every change to a firm mandi's settings
     * locks it first, so two owners changing rules at once take turns.
     */
    Optional<FirmMandi> lockFirmMandi(long firmId, long mandiId);

    /** Every charge rule of the firm mandi, past and future included. */
    List<ChargeRule> findChargeRules(long firmMandiId);

    Optional<ChargeRule> findChargeRule(long firmMandiId, UUID publicId);

    ChargeRule saveChargeRule(ChargeRule rule);

    List<WeightDeductionRule> findWeightDeductionRules(long firmMandiId);

    Optional<WeightDeductionRule> findWeightDeductionRule(long firmMandiId, UUID publicId);

    WeightDeductionRule saveWeightDeductionRule(WeightDeductionRule rule);

    List<RoundingRule> findRoundingRules(long firmMandiId);

    Optional<RoundingRule> findRoundingRule(long firmMandiId, UUID publicId);

    RoundingRule saveRoundingRule(RoundingRule rule);

    List<MandiCropDefault> findBagWeights(long firmMandiId);

    Optional<MandiCropDefault> findBagWeight(long firmMandiId, UUID publicId);

    MandiCropDefault saveBagWeight(MandiCropDefault bagWeight);
}
