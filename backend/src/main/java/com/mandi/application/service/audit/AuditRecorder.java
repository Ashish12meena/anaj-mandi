package com.mandi.application.service.audit;

import java.time.Clock;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.out.AuditEntry;
import com.mandi.application.port.out.AuditLogRepositoryPort;
import com.mandi.domain.enums.AuditAction;

/**
 * Door (docs/architecture.md 3.4): the only class that writes {@code audit_log}. It joins the
 * caller's transaction, so the audit row and the change are saved together or not at all.
 * Never pass a password, a password hash or an OTP in {@code before} / {@code after}.
 */
@Service
public class AuditRecorder {

    private final AuditLogRepositoryPort auditLog;
    private final Clock clock;

    AuditRecorder(AuditLogRepositoryPort auditLog, Clock clock) {
        this.auditLog = auditLog;
        this.clock = clock;
    }

    /**
     * @param firmId null for a platform-level row (administrator change, login block)
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(Long firmId, Long userId, String entityType, Long entityId, AuditAction action,
                       Map<String, Object> before, Map<String, Object> after, String reason) {
        auditLog.append(new AuditEntry(firmId, userId, entityType, entityId, action, before, after, reason,
                clock.instant()));
    }
}
