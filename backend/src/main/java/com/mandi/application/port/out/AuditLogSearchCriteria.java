package com.mandi.application.port.out;

import java.time.Instant;

import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.AuditActivity;
import com.mandi.domain.enums.AuditRecordType;

/**
 * Filters of the firm's audit log (guideline 8.22); a null filter is not applied.
 *
 * @param from   entries at or after this moment
 * @param to     entries before this moment
 * @param userId who acted
 * @param page   0-based
 */
public record AuditLogSearchCriteria(Instant from, Instant to, Long userId, AuditRecordType type, AuditAction action,
                                     AuditActivity activity, int page, int size) {
}
