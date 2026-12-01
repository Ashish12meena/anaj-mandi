package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * State of an idempotency key.
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (idempotency_keys.status).
 */
public enum IdempotencyStatus {
    IN_PROGRESS,
    COMPLETED;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = IdempotencyStatus.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<IdempotencyStatus> {
        public JpaConverter() {
            super(IdempotencyStatus.class);
        }
    }
}
