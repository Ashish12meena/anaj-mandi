package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * How a value is rounded (PRD 5.6). Maps to java.math.RoundingMode in the calculation.
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (rounding_rules.mode, standard_rounding_rules.mode).
 */
public enum RoundingMethod {
    HALF_UP,
    HALF_DOWN,
    UP,
    DOWN;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = RoundingMethod.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<RoundingMethod> {
        public JpaConverter() {
            super(RoundingMethod.class);
        }
    }
}
