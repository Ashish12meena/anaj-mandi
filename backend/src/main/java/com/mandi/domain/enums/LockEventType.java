package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * Kind of lock-date change (PRD 20.4).
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (lock_events.event_type).
 */
public enum LockEventType {
    LOCK,
    UNLOCK,
    YEAR_CLOSE;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = LockEventType.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<LockEventType> {
        public JpaConverter() {
            super(LockEventType.class);
        }
    }
}
