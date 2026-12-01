package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * What was printed (PRD 10.3).
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (print_log.document_type).
 */
public enum PrintDocumentType {
    PURCHASE_BILL,
    SALE_BILL,
    FARMER_STATEMENT,
    CLIENT_STATEMENT,
    REGISTER;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = PrintDocumentType.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<PrintDocumentType> {
        public JpaConverter() {
            super(PrintDocumentType.class);
        }
    }
}
