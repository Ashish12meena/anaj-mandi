package com.mandi.application.port.out;

/** The audit log (sql/v1/13_audit.sql). Append-only; used only by {@code AuditRecorder}. */
public interface AuditLogRepositoryPort {

    void append(AuditEntry entry);
}
