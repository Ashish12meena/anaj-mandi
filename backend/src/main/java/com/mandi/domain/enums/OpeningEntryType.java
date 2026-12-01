package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * Kind of opening balance (PRD 16).
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (opening_balance_entries.entry_type).
 */
public enum OpeningEntryType {
    MONEY_ACCOUNT,
    FARMER,
    CLIENT,
    STOCK,
    UNPAID_EXPENSE;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = OpeningEntryType.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<OpeningEntryType> {
        public JpaConverter() {
            super(OpeningEntryType.class);
        }
    }
}
