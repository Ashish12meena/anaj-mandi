package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * Whether an expense has been paid (PRD 15.3).
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (expenses.payment_status).
 */
public enum ExpensePaymentStatus {
    UNPAID,
    PAID;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = ExpensePaymentStatus.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<ExpensePaymentStatus> {
        public JpaConverter() {
            super(ExpensePaymentStatus.class);
        }
    }
}
