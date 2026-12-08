package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.audit.PrintLog;

/** Writes to {@code print_log} (append-only). */
public interface PrintLogCommandRepository extends JpaRepository<PrintLog, Long> {
}
