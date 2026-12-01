package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * Status of receipts, transfers, adjustments, payments, expenses and opening balances (PRD 21).
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (expenses.status, opening_balance_entries.status, payments.status, stock_adjustments.status, stock_receipts.status, stock_transfers.status).
 */
public enum RecordStatus {
    ACTIVE,
    CANCELLED;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = RecordStatus.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<RecordStatus> {
        public JpaConverter() {
            super(RecordStatus.class);
        }
    }
}
