package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * An allocation is released when its payment or target is cancelled.
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (payment_allocations.status).
 */
public enum AllocationStatus {
    ACTIVE,
    RELEASED;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = AllocationStatus.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<AllocationStatus> {
        public JpaConverter() {
            super(AllocationStatus.class);
        }
    }
}
