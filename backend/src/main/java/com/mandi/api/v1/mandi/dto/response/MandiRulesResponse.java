package com.mandi.api.v1.mandi.dto.response;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.ChargeAppliesTo;
import com.mandi.domain.enums.ChargeBasis;
import com.mandi.domain.enums.ChargeTreatment;
import com.mandi.domain.enums.ExpenseCategoryKey;
import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.RoundingMethod;
import com.mandi.domain.enums.RoundingTarget;
import com.mandi.domain.enums.WeightDeductionBasis;

/**
 * Every rule of one firm mandi: past, current and future (PRD 5.4-5.8). Decimals are strings.
 * A rule with {@code isActive} false was replaced by one starting the same day.
 *
 * @param today    the business date (India): rules with effectiveTo before it are history
 * @param lockDate books locked up to this date; rule dates must be after it
 */
public record MandiRulesResponse(MembershipRole myRole, UUID mandiId, LocalDate today, LocalDate lockDate,
                                 List<Charge> charges, List<WeightRule> weightRules, List<Rounding> roundingRules,
                                 List<BagWeight> bagWeights, List<Category> expenseCategories) {

    /** @param crop null = all crops */
    public record Charge(UUID id, ChargeAppliesTo appliesTo, CropName crop, String nameEn, String nameHi, String description,
                         ChargeBasis basis, String rate, ChargeTreatment treatment, UUID expenseCategoryId,
                         boolean autoApply, int sortOrder, LocalDate effectiveFrom, LocalDate effectiveTo,
                         boolean isActive, boolean fromStandard) {
    }

    public record WeightRule(UUID id, CropName crop, WeightDeductionBasis basis, String value, LocalDate effectiveFrom,
                             LocalDate effectiveTo, boolean isActive, boolean fromStandard) {
    }

    public record Rounding(UUID id, RoundingTarget target, String precision, RoundingMethod mode, LocalDate effectiveFrom,
                           LocalDate effectiveTo, boolean isActive, boolean fromStandard) {
    }

    public record BagWeight(UUID id, CropName crop, String bagWeightKg, LocalDate effectiveFrom, LocalDate effectiveTo,
                            boolean isActive, boolean fromStandard) {
    }

    public record CropName(UUID id, String nameEn, String nameHi) {
    }

    /** @param systemKey set on the 10 seeded categories (translated by the app) */
    public record Category(UUID id, String nameEn, String nameHi, ExpenseCategoryKey systemKey, boolean isActive) {
    }
}
