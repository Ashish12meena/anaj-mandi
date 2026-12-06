package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.settings.WeightDeductionRule;

/** Writes to {@code weight_deduction_rules}. */
public interface WeightDeductionRuleCommandRepository extends JpaRepository<WeightDeductionRule, Long> {
}
