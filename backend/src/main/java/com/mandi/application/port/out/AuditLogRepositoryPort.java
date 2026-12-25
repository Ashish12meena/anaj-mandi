package com.mandi.application.port.out;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import com.mandi.domain.entity.audit.PrintLog;

/**
 * The audit log and the print log (db/migration/V1_13__audit.sql). Append-only: rows are added only by
 * {@code AuditRecorder}, and read back only for the firm's Audit Log and Activity screens.
 */
public interface AuditLogRepositoryPort {

    void append(AuditEntry entry);

    void appendPrint(PrintLog print);

    /** One page of the firm's own entries (never the platform-level ones), newest first. */
    AuditLogPage search(long firmId, AuditLogSearchCriteria criteria);

    /** The firm's entries from {@code from} (included) to {@code to} (not included), counted per person and kind. */
    List<ActivityCountRow> activity(long firmId, Instant from, Instant to);

    /** Each person's latest entry in this firm, by user id. */
    Map<Long, Instant> latestEntries(long firmId);

    /**
     * The records the entries are about, by {@code audit_log.entity_id}, for one entity type. A record
     * that no longer exists (a deleted draft) or is not the firm's is simply missing from the answer.
     */
    Map<Long, AuditRecordRef> references(long firmId, String entityType, Collection<Long> ids);

    /** The names of the firm's things with these internal ids (system crops and mandis included). */
    Map<Long, String> names(long firmId, AuditNameKind kind, Collection<Long> ids);
}
