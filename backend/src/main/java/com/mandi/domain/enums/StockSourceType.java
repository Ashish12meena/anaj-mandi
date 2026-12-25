package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * The record a stock movement came from.
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (stock_movements.source_type).
 */
public enum StockSourceType {
    STOCK_RECEIPT,
    SALE,
    STOCK_TRANSFER,
    STOCK_ADJUSTMENT,
    OPENING_BALANCE_ENTRY,
    STOCK_BAG_CORRECTION;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = StockSourceType.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<StockSourceType> {
        public JpaConverter() {
            super(StockSourceType.class);
        }
    }
}
