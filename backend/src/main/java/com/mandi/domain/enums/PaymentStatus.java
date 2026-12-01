package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * How much of a purchase or sale has been paid (PRD 21).
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (purchases.payment_status, sales.payment_status).
 */
public enum PaymentStatus {
    UNPAID,
    PARTIALLY_PAID,
    PAID;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = PaymentStatus.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<PaymentStatus> {
        public JpaConverter() {
            super(PaymentStatus.class);
        }
    }
}
