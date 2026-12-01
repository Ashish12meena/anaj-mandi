package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * How a weight deduction is calculated (PRD 5.5).
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (standard_weight_deduction_rules.basis, weight_deduction_rules.basis).
 */
public enum WeightDeductionBasis {
    PER_BAG_KG,
    PER_QUINTAL_KG,
    PERCENT_OF_GROSS;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = WeightDeductionBasis.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<WeightDeductionBasis> {
        public JpaConverter() {
            super(WeightDeductionBasis.class);
        }
    }
}
