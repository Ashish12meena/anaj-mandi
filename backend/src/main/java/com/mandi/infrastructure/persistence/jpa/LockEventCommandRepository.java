package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.period.LockEvent;

/** Writes to {@code lock_events} (append-only). */
public interface LockEventCommandRepository extends JpaRepository<LockEvent, Long> {
}
