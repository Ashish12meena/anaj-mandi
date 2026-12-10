package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.masters.StandardWeightDeductionRule;

/** Writes StandardWeightDeductionRule rows: the platform administrator's standard settings. */
public interface StandardWeightDeductionRuleCommandRepository extends JpaRepository<StandardWeightDeductionRule, Long> {
}
