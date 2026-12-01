package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * Kind of money movement (PRD 13.3).
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (payments.kind).
 */
public enum PaymentKind {
    FARMER_PAYMENT,
    CLIENT_RECEIPT,
    EXPENSE_PAYMENT,
    OWNER_CAPITAL_IN,
    OWNER_WITHDRAWAL,
    ACCOUNT_TRANSFER;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = PaymentKind.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<PaymentKind> {
        public JpaConverter() {
            super(PaymentKind.class);
        }
    }
}
