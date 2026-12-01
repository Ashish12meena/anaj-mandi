package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * Weight used for the purchase amount (PRD 5.3).
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (firm_mandis.amount_weight_basis, mandis.amount_weight_basis).
 */
public enum AmountWeightBasis {
    NET_WEIGHT,
    GROSS_WEIGHT;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = AmountWeightBasis.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<AmountWeightBasis> {
        public JpaConverter() {
            super(AmountWeightBasis.class);
        }
    }
}
