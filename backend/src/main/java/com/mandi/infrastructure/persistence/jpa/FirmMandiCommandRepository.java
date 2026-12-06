package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.settings.FirmMandi;

/** Writes to {@code firm_mandis}. */
public interface FirmMandiCommandRepository extends JpaRepository<FirmMandi, Long> {
}
