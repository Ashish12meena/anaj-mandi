package com.mandi.application.port.in.dto;

import java.util.List;

/**
 * One page of the audit log, newest first; {@code page} is 1-based. {@code members}: everyone who has
 * been a member of the firm, for the "user" filter.
 */
public record AuditLogResult(List<AuditEventResult> items, long total, int page, int size,
                             List<AuditMemberResult> members) {
}
