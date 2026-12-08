package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.AmountWeightBasis;
import com.mandi.domain.enums.BagWeightSource;
import com.mandi.domain.enums.ChargeBasis;
import com.mandi.domain.enums.ChargeTreatment;
import com.mandi.domain.enums.PartBagMode;
import com.mandi.domain.enums.RoundingMethod;
import com.mandi.domain.enums.RoundingTarget;
import com.mandi.domain.enums.WeightDeductionBasis;

/**
 * What the purchase calculation works with on one date (PRD 9.2 step 6, Data Model 11.1): the
 * same shape as {@code PurchaseSettings} in both calculation engines.
 *
 * @param bagWeightDefault mandi + crop default, else the firm's crop default; null = must be typed
 * @param rounding         one rule per target; a target without one uses the default
 */
public record PurchaseSettingsResult(UUID mandiId, UUID cropId, LocalDate date, BagWeightDefault bagWeightDefault,
                                     List<WeightDeduction> weightDeductions, AmountWeightBasis amountWeightBasis,
                                     List<Charge> charges, List<Rounding> rounding, PartBagMode partBagMode,
                                     BigDecimal partBagMinKg) {

    public record BagWeightDefault(BigDecimal value, BagWeightSource source) {
    }

    public record WeightDeduction(WeightDeductionBasis basis, BigDecimal value) {
    }

    /** A charge rule: automatic, or optional (the user adds it). */
    public record Charge(UUID id, String nameEn, String nameHi, ChargeBasis basis, BigDecimal rate,
                         ChargeTreatment treatment, boolean autoApply, UUID expenseCategoryId) {
    }

    public record Rounding(RoundingTarget target, BigDecimal precision, RoundingMethod mode) {
    }
}
