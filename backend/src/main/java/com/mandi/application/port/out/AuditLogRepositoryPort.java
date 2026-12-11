package com.mandi.application.port.out;

import java.util.Collection;
import java.util.Map;

import com.mandi.domain.entity.audit.PrintLog;

/**
 * The audit log and the print log (sql/v1/13_audit.sql). Append-only: rows are added only by
 * {@code AuditRecorder}, and read back only for the firm's Audit Log screen.
 */
public interface AuditLogRepositoryPort {

    void append(AuditEntry entry);

    void appendPrint(PrintLog print);

    /** One page of the firm's own entries (never the platform-level ones), newest first. */
    AuditLogPage search(long firmId, AuditLogSearchCriteria criteria);

    /**
     * The records the entries are about, by {@code audit_log.entity_id}, for one entity type. A record
     * that no longer exists (a deleted draft) or is not the firm's is simply missing from the answer.
     */
    Map<Long, AuditRecordRef> references(long firmId, String entityType, Collection<Long> ids);

    /** The names of the firm's things with these internal ids (system crops and mandis included). */
    Map<Long, String> names(long firmId, AuditNameKind kind, Collection<Long> ids);
}
