package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.ChargeTreatment;
import com.mandi.domain.enums.RateUnit;
import com.mandi.domain.enums.WeightInputMode;

/**
 * A purchase as typed so far (PRD 9.3), saved as a draft. Everything but the date and the mandi
 * may still be missing; confirming checks that nothing is.
 *
 * @param purchaseId   null when creating
 * @param bagWeightKg  typed on this purchase; null = the default from the settings
 * @param addedRuleIds optional charge rules the user added (rule ids)
 * @param oneOffs      lines typed for this purchase only (PRD 9.5)
 * @param lines        removals and overrides, by rule id or one-off key
 */
public record SavePurchaseCommand(Long firmId, Long actorUserId, UUID purchaseId, LocalDate purchaseDate, UUID mandiId,
                                  UUID farmerId, UUID cropId, UUID godownId, WeightInputMode weightMode,
                                  Integer bagCount, BigDecimal bagWeightKg, BigDecimal extraWeightKg,
                                  BigDecimal actualWeightKg, BigDecimal rate, RateUnit rateUnit, Integer vehicleCount,
                                  List<UUID> addedRuleIds, List<OneOff> oneOffs, List<LineChoice> lines,
                                  String variety, BigDecimal moisturePercent, String qualityNote, String lotRef,
                                  String vehicleNo, String weighmentRef, String notes) {

    /** A fixed-amount line for this purchase only; {@code key} names it in {@link #lines}. */
    public record OneOff(String key, String nameEn, String nameHi, BigDecimal amount, ChargeTreatment treatment,
                         UUID expenseCategoryId) {
    }

    /** {@code ruleId}: a rule's id or a one-off key. An override needs a reason. */
    public record LineChoice(String ruleId, boolean removed, BigDecimal overrideAmount, String overrideReason) {
    }
}
