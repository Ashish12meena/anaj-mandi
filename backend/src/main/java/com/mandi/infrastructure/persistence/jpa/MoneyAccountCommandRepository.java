package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.ledger.MoneyAccount;

/** Writes to {@code money_accounts}. */
public interface MoneyAccountCommandRepository extends JpaRepository<MoneyAccount, Long> {
}
