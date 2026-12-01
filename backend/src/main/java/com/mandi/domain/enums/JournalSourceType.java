package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * The record a journal entry was posted for.
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (journal_entries.source_type).
 */
public enum JournalSourceType {
    PURCHASE,
    STOCK_RECEIPT,
    SALE,
    PAYMENT,
    EXPENSE,
    FARMER_ADJUSTMENT_REQUEST,
    STOCK_ADJUSTMENT,
    OPENING_BALANCE_ENTRY;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = JournalSourceType.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<JournalSourceType> {
        public JpaConverter() {
            super(JournalSourceType.class);
        }
    }
}
