package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * Voucher series of a payment, worked out by the database from its kind.
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (payments.doc_series).
 */
public enum DocSeries {
    RECEIPT,
    PAYMENT;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = DocSeries.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<DocSeries> {
        public JpaConverter() {
            super(DocSeries.class);
        }
    }
}
