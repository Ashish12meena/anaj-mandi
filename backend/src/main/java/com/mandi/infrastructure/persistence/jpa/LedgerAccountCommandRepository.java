package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.ledger.LedgerAccount;

/** Writes to {@code ledger_accounts}. */
public interface LedgerAccountCommandRepository extends JpaRepository<LedgerAccount, Long> {
}
