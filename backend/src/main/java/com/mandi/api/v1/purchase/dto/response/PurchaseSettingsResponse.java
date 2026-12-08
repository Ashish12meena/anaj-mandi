package com.mandi.api.v1.purchase.dto.response;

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
 * The rules a purchase on this date calculates with: the shape of {@code PurchaseSettings} in the
 * calculation engines. Decimals are strings; a rounding target left out uses the default (weights
 * 0.001, money 0.01, half up).
 */
public record PurchaseSettingsResponse(UUID mandiId, UUID cropId, LocalDate date, BagWeightDefault bagWeightDefault,
                                       List<WeightDeduction> weightDeductions, AmountWeightBasis amountWeightBasis,
                                       List<Charge> charges, List<Rounding> rounding, PartBag partBag) {

    public record BagWeightDefault(String value, BagWeightSource source) {
    }

    public record WeightDeduction(WeightDeductionBasis basis, String value) {
    }

    public record Charge(UUID id, String nameEn, String nameHi, ChargeBasis basis, String rate,
                         ChargeTreatment treatment, boolean autoApply, UUID expenseCategoryId) {
    }

    public record Rounding(RoundingTarget target, String precision, RoundingMethod mode) {
    }

    public record PartBag(PartBagMode mode, String minKg) {
    }
}
