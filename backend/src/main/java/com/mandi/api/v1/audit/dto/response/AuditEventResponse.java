package com.mandi.api.v1.audit.dto.response;

import java.time.Instant;
import java.util.List;

import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.AuditRecordType;

/**
 * One audit log entry. {@code entity} is the precise kind of record (e.g. {@code charge_rule}),
 * {@code type} its group for the filter. {@code ref}: number or name, null for a draft or a record
 * that is gone. {@code link}: where to open it, null when it can't be opened.
 */
public record AuditEventResponse(Instant at, String user, AuditAction action, AuditRecordType type, String entity,
                                 String ref, String party, AuditLinkResponse link, List<AuditChangeResponse> changes,
                                 String reason) {
}
