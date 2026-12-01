package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * Number series of a document sequence (PRD 18).
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (document_sequences.doc_type).
 */
public enum DocumentType {
    PURCHASE,
    SALE,
    PAYMENT,
    RECEIPT,
    EXPENSE;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = DocumentType.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<DocumentType> {
        public JpaConverter() {
            super(DocumentType.class);
        }
    }
}
