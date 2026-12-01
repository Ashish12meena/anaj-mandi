package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * Screen / bill language (PRD 4.7).
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (firms.default_bill_language, print_log.language, users.preferred_language).
 */
public enum Language {
    EN,
    HI;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = Language.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<Language> {
        public JpaConverter() {
            super(Language.class);
        }
    }
}
