package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * How a charge is calculated (PRD 5.4).
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (charge_rules.basis, purchase_charge_lines.basis, sale_charge_lines.basis, standard_charge_rules.basis).
 */
public enum ChargeBasis {
    PER_QUINTAL,
    PER_KG,
    PER_BAG,
    PER_VEHICLE,
    PERCENT,
    FIXED;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = ChargeBasis.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<ChargeBasis> {
        public JpaConverter() {
            super(ChargeBasis.class);
        }
    }
}
