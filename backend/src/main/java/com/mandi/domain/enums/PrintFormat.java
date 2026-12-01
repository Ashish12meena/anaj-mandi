package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * Paper format of a print.
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (print_log.format).
 */
public enum PrintFormat {
    A4,
    RECEIPT;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = PrintFormat.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<PrintFormat> {
        public JpaConverter() {
            super(PrintFormat.class);
        }
    }
}
