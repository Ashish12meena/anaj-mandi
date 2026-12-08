package com.mandi.api.v1.admin.dto.response;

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
 * A supported mandi with its current standard settings, what a firm adding it now would copy
 * (PRD 5.1). Decimals are strings.
 */
public record AdminMandiDetailResponse(AdminMandiResponse mandi, AmountWeightBasis amountWeightBasis, PartBagMode partBagMode,
                                       String partBagMinKg, List<Charge> charges, List<WeightRule> weightRules,
                                       List<Rounding> roundingRules, List<BagWeight> bagWeights) {

    /** @param crop null = all crops */
    public record Charge(UUID id, ChargeAppliesTo appliesTo, CropName crop, String nameEn, String nameHi, String description,
                         ChargeBasis basis, String rate, ChargeTreatment treatment, ExpenseCategoryKey expenseCategoryKey,
                         boolean autoApply, int sortOrder) {
    }

    /** @param crop null = all crops */
    public record WeightRule(UUID id, CropName crop, WeightDeductionBasis basis, String value) {
    }

    public record Rounding(UUID id, RoundingTarget target, String precision, RoundingMethod mode) {
    }

    public record BagWeight(UUID id, CropName crop, String bagWeightKg) {
    }

    public record CropName(UUID id, String nameEn, String nameHi) {
    }
}
