package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * Role of a user in a firm (PRD 4.6).
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (firm_memberships.role).
 */
public enum MembershipRole {
    OWNER,
    STAFF;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = MembershipRole.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<MembershipRole> {
        public JpaConverter() {
            super(MembershipRole.class);
        }
    }
}
