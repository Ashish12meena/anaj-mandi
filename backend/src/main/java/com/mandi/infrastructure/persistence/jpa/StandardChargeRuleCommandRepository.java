package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.masters.StandardChargeRule;

/** Writes StandardChargeRule rows: the platform administrator's standard settings. */
public interface StandardChargeRuleCommandRepository extends JpaRepository<StandardChargeRule, Long> {
}
