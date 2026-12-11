package com.mandi.application.port.out;

import java.time.Instant;
import java.util.Map;

import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.AuditRecordType;

/**
 * One stored audit log row, read back, with the name of who acted and the group its record is in.
 * {@code before} / {@code after} are the stored JSON objects, null when none was stored. They may
 * hold internal ids (e.g. {@code cropId}): they never leave the backend as they are.
 */
public record AuditLogRow(Instant at, Long userId, String userName, String entityType, Long entityId, AuditAction action,
                          AuditRecordType type, Map<String, Object> before, Map<String, Object> after, String reason) {
}
