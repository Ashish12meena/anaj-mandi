package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.audit.AuditLog;

/** Writes to {@code audit_log (append-only: save only)}. */
public interface AuditLogCommandRepository extends JpaRepository<AuditLog, Long> {
}
