package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * Which value a rounding rule rounds (PRD 5.6).
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (rounding_rules.target, standard_rounding_rules.target).
 */
public enum RoundingTarget {
    BAG_WEIGHT,
    GROSS_WEIGHT,
    WEIGHT_DEDUCTION,
    NET_WEIGHT,
    CHARGE_AMOUNT,
    GROSS_AMOUNT,
    NET_PAYABLE;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = RoundingTarget.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<RoundingTarget> {
        public JpaConverter() {
            super(RoundingTarget.class);
        }
    }
}
