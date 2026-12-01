package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * Who bears a charge. Purchase: DEDUCT_FROM_FARMER / FIRM_PAYS. Sale: DEDUCT_FROM_INVOICE / FIRM_PAYS / OTHER_PARTY.
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (charge_rules.treatment, purchase_charge_lines.treatment, sale_charge_lines.treatment, standard_charge_rules.treatment).
 */
public enum ChargeTreatment {
    DEDUCT_FROM_FARMER,
    FIRM_PAYS,
    DEDUCT_FROM_INVOICE,
    OTHER_PARTY;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = ChargeTreatment.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<ChargeTreatment> {
        public JpaConverter() {
            super(ChargeTreatment.class);
        }
    }
}
