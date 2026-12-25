package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * Kind of stock movement.
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (stock_movements.movement_type).
 */
public enum MovementType {
    PURCHASE_RECEIPT,
    SALE_DISPATCH,
    TRANSFER_OUT,
    TRANSFER_IN,
    ADJUSTMENT,
    OPENING,
    REVERSAL,
    /** Bags only: no weight and no value. */
    BAG_CORRECTION;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = MovementType.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<MovementType> {
        public JpaConverter() {
            super(MovementType.class);
        }
    }
}
