package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.firm.Godown;

/** Writes to {@code godowns}. */
public interface GodownCommandRepository extends JpaRepository<Godown, Long> {
}
