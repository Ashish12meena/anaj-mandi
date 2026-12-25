package com.mandi.application.port.in.dto;

import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.AuditActivity;
import com.mandi.domain.enums.AuditRecordType;

/**
 * Filters of the audit log; null ones are not applied. {@code from} / {@code to} are business dates
 * (India time), both included.
 *
 * @param memberId the firm membership of the person who acted (Settings → Users)
 * @param page     1-based; default 1
 * @param size     default 25, at most 100
 */
public record AuditLogQuery(Long firmId, Long actorUserId, LocalDate from, LocalDate to, UUID memberId,
                            AuditRecordType type, AuditAction action, AuditActivity activity, Integer page, Integer size) {
}
