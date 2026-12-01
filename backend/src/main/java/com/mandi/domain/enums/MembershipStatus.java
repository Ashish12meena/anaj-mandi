package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * State of a user's access to a firm.
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (firm_memberships.status).
 */
public enum MembershipStatus {
    INVITED,
    ACTIVE,
    DEACTIVATED;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = MembershipStatus.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<MembershipStatus> {
        public JpaConverter() {
            super(MembershipStatus.class);
        }
    }
}
