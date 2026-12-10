package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.masters.StandardRoundingRule;

/** Writes StandardRoundingRule rows: the platform administrator's standard settings. */
public interface StandardRoundingRuleCommandRepository extends JpaRepository<StandardRoundingRule, Long> {
}
