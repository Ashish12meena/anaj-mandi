package com.mandi.domain.calculation;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

import com.mandi.domain.enums.RateUnit;
import com.mandi.domain.enums.WeightInputMode;

/**
 * What the user typed for a purchase (PRD 9.3). The same shape as {@code PurchaseInput} in the
 * TypeScript engine. A null number has not been typed yet; numbers are zero or more (the use case
 * checks the format before calculating).
 *
 * @param bagCount      full bags; null with an actual weight = worked out from the bag weight
 * @param bagWeightKg   typed on this purchase; replaces the default (PRD 5.7 step 1)
 * @param extraWeightKg bags mode: loose weight of a part-filled bag, added to bags x bag weight
 * @param vehicleCount  null = 1
 * @param addedRuleIds  optional (not automatic) charges the user added
 * @param lines         removals and overrides, by charge id
 */
public record PurchaseInput(WeightInputMode weightMode, BigDecimal bagCount, BigDecimal bagWeightKg,
                            BigDecimal extraWeightKg, BigDecimal actualWeightKg, BigDecimal rate, RateUnit rateUnit,
                            BigDecimal vehicleCount, List<String> addedRuleIds, List<LineChoice> lines) {

    public PurchaseInput {
        Objects.requireNonNull(weightMode, "weightMode");
        rateUnit = Objects.requireNonNullElse(rateUnit, RateUnit.PER_QUINTAL);
        addedRuleIds = List.copyOf(Objects.requireNonNullElse(addedRuleIds, List.of()));
        lines = List.copyOf(Objects.requireNonNullElse(lines, List.of()));
    }

    /** A user's change to one charge line (PRD 9.5). An override needs a reason (checked by the use case). */
    public record LineChoice(String ruleId, boolean removed, BigDecimal overrideAmount, String overrideReason) {
    }
}
