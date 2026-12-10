package com.mandi.infrastructure.persistence.jpa;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

import com.mandi.domain.entity.masters.StandardWeightDeductionRule;

/** Reads from {@code standard_weight_deduction_rules}: a mandi's standard settings, copied into new firms. */
public interface StandardWeightDeductionRuleQueryRepository extends Repository<StandardWeightDeductionRule, Long> {

    List<StandardWeightDeductionRule> findByMandiIdAndIsActiveTrueOrderByIdAsc(Long mandiId);

    List<StandardWeightDeductionRule> findByMandiIdAndChangedInVersionGreaterThanOrderByIdAsc(Long mandiId, Integer version);

    Optional<StandardWeightDeductionRule> findByMandiIdAndPublicIdAndIsActiveTrue(Long mandiId, UUID publicId);
}
