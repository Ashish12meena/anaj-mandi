package com.mandi.api.v1.audit.dto.response;

import java.util.List;

/**
 * One page of the audit log, newest first; {@code page} is 1-based. {@code members}: everyone who has
 * been a member of the firm, for the person filter.
 */
public record AuditLogResponse(List<AuditEventResponse> items, long total, int page, int size,
                               List<AuditMemberResponse> members) {
}
