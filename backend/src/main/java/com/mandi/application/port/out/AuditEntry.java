package com.mandi.application.port.out;

import java.time.Instant;
import java.util.Map;

import com.mandi.domain.enums.AuditAction;

/**
 * One audit log row, before it is stored. {@code before} / {@code after} are written as JSON.
 * {@code firmId} null = a platform-level row (administrator changes, login blocks).
 * Never put a password, a password hash or an OTP in here.
 */
public record AuditEntry(Long firmId, Long userId, String entityType, Long entityId, AuditAction action,
                         Map<String, Object> before, Map<String, Object> after, String reason, Instant at) {
}
