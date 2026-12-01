package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * How money was paid or received.
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (payments.mode).
 */
public enum PaymentMode {
    CASH,
    UPI,
    NEFT_RTGS,
    CHEQUE,
    OTHER;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = PaymentMode.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<PaymentMode> {
        public JpaConverter() {
            super(PaymentMode.class);
        }
    }
}
