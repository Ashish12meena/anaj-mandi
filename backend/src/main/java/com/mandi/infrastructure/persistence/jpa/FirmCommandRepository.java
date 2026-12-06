package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.firm.Firm;

/** Writes to {@code firms}. */
public interface FirmCommandRepository extends JpaRepository<Firm, Long> {
}
