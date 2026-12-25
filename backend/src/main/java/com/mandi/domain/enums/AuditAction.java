package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * What an audit log entry records.
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (audit_log.action).
 */
public enum AuditAction {
    CREATE,
    UPDATE,
    DELETE,
    CONFIRM,
    CANCEL,
    APPROVE,
    REJECT,
    OVERRIDE,
    REMOVE_LINE,
    LOCK,
    UNLOCK,
    YEAR_CLOSE,
    APPLY_STANDARD,
    PUBLISH_STANDARD,
    PRINT,
    EXPORT,
    LOGIN_BLOCKED,
    ADMIN_CHANGE;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = AuditAction.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<AuditAction> {
        public JpaConverter() {
            super(AuditAction.class);
        }
    }
}
