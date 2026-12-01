package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * Whether a charge rule is for purchases or sales.
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (charge_rules.applies_to, standard_charge_rules.applies_to).
 */
public enum ChargeAppliesTo {
    PURCHASE,
    SALE;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = ChargeAppliesTo.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<ChargeAppliesTo> {
        public JpaConverter() {
            super(ChargeAppliesTo.class);
        }
    }
}
