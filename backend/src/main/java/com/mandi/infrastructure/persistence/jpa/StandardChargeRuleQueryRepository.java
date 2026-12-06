package com.mandi.infrastructure.persistence.jpa;

import java.util.List;

import org.springframework.data.repository.Repository;

import com.mandi.domain.entity.masters.StandardChargeRule;

/** Reads from {@code standard_charge_rules}: a mandi's standard settings, copied into new firms. */
public interface StandardChargeRuleQueryRepository extends Repository<StandardChargeRule, Long> {

    List<StandardChargeRule> findByMandiIdAndIsActiveTrueOrderBySortOrderAscIdAsc(Long mandiId);

    List<StandardChargeRule> findByMandiIdAndChangedInVersionGreaterThanOrderBySortOrderAscIdAsc(Long mandiId, Integer version);
}
