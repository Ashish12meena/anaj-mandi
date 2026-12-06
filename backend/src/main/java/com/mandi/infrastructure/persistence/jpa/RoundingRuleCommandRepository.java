package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.settings.RoundingRule;

/** Writes to {@code rounding_rules}. */
public interface RoundingRuleCommandRepository extends JpaRepository<RoundingRule, Long> {
}
