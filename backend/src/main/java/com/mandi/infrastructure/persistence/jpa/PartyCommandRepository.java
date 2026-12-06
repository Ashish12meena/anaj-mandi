package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.parties.Party;

/** Writes to {@code parties}. */
public interface PartyCommandRepository extends JpaRepository<Party, Long> {
}
