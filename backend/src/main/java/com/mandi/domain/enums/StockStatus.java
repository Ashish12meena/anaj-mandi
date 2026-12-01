package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * How much of a purchase has been received (PRD 21).
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (purchases.stock_status).
 */
public enum StockStatus {
    NOT_RECEIVED,
    PARTIALLY_RECEIVED,
    RECEIVED;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = StockStatus.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<StockStatus> {
        public JpaConverter() {
            super(StockStatus.class);
        }
    }
}
