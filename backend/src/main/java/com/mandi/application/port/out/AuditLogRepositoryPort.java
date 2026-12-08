package com.mandi.application.port.out;

import com.mandi.domain.entity.audit.PrintLog;

/** The audit log and the print log (sql/v1/13_audit.sql). Append-only; used only by {@code AuditRecorder}. */
public interface AuditLogRepositoryPort {

    void append(AuditEntry entry);

    void appendPrint(PrintLog print);
}
