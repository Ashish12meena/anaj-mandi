package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.settings.ChargeRule;

/** Writes to {@code charge_rules}. */
public interface ChargeRuleCommandRepository extends JpaRepository<ChargeRule, Long> {
}
