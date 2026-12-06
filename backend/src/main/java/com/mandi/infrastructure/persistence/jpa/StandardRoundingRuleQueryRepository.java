package com.mandi.infrastructure.persistence.jpa;

import java.util.List;

import org.springframework.data.repository.Repository;

import com.mandi.domain.entity.masters.StandardRoundingRule;

/** Reads from {@code standard_rounding_rules}: a mandi's standard settings, copied into new firms. */
public interface StandardRoundingRuleQueryRepository extends Repository<StandardRoundingRule, Long> {

    List<StandardRoundingRule> findByMandiIdAndIsActiveTrueOrderByIdAsc(Long mandiId);

    List<StandardRoundingRule> findByMandiIdAndChangedInVersionGreaterThanOrderByIdAsc(Long mandiId, Integer version);
}
