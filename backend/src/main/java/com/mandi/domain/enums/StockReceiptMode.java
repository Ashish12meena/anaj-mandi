package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * When a purchase's stock is recorded (PRD 11.2).
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (firms.stock_receipt_mode).
 */
public enum StockReceiptMode {
    ON_CONFIRM,
    ON_RECEIPT;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = StockReceiptMode.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<StockReceiptMode> {
        public JpaConverter() {
            super(StockReceiptMode.class);
        }
    }
}
