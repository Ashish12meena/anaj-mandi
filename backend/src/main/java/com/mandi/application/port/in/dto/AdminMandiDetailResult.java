package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.AmountWeightBasis;
import com.mandi.domain.enums.ChargeAppliesTo;
import com.mandi.domain.enums.ChargeBasis;
import com.mandi.domain.enums.ChargeTreatment;
import com.mandi.domain.enums.ExpenseCategoryKey;
import com.mandi.domain.enums.PartBagMode;
import com.mandi.domain.enums.RoundingMethod;
import com.mandi.domain.enums.RoundingTarget;
import com.mandi.domain.enums.WeightDeductionBasis;

/**
 * A supported mandi with its current standard settings (the active rows): what a firm that adds
 * the mandi now would copy (PRD 5.1).
 */
public record AdminMandiDetailResult(AdminMandiResult mandi, AmountWeightBasis amountWeightBasis, PartBagMode partBagMode,
                                     BigDecimal partBagMinKg, List<Charge> charges, List<WeightRule> weightRules,
                                     List<Rounding> roundingRules, List<BagWeight> bagWeights) {

    /** @param crop null = all crops */
    public record Charge(UUID id, ChargeAppliesTo appliesTo, CropRef crop, String nameEn, String nameHi, String description,
                         ChargeBasis basis, BigDecimal rate, ChargeTreatment treatment, ExpenseCategoryKey expenseCategoryKey,
                         boolean autoApply, int sortOrder) {
    }

    /** @param crop null = all crops */
    public record WeightRule(UUID id, CropRef crop, WeightDeductionBasis basis, BigDecimal value) {
    }

    public record Rounding(UUID id, RoundingTarget target, BigDecimal precision, RoundingMethod mode) {
    }

    public record BagWeight(UUID id, CropRef crop, BigDecimal bagWeightKg) {
    }

    public record CropRef(UUID id, String nameEn, String nameHi) {
    }
}
