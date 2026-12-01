package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * Farmer or client (PRD 7).
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (parties.party_type).
 */
public enum PartyType {
    FARMER,
    CLIENT;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = PartyType.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<PartyType> {
        public JpaConverter() {
            super(PartyType.class);
        }
    }
}
