package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * Unit of a purchase / sale rate.
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (purchases.rate_unit, sales.rate_unit).
 */
public enum RateUnit {
    PER_QUINTAL,
    PER_KG,
    PER_BAG;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = RateUnit.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<RateUnit> {
        public JpaConverter() {
            super(RateUnit.class);
        }
    }
}
