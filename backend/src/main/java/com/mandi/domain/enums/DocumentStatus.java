package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * Status of a purchase or sale (PRD 21).
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (purchases.status, sales.status).
 */
public enum DocumentStatus {
    DRAFT,
    CONFIRMED,
    CANCELLED;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = DocumentStatus.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<DocumentStatus> {
        public JpaConverter() {
            super(DocumentStatus.class);
        }
    }
}
