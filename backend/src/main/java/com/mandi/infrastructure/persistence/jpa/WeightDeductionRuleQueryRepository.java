package com.mandi.infrastructure.persistence.jpa;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

import com.mandi.domain.entity.settings.WeightDeductionRule;

/** Reads from {@code weight_deduction_rules}. */
public interface WeightDeductionRuleQueryRepository extends Repository<WeightDeductionRule, Long> {

    List<WeightDeductionRule> findByFirmMandiIdOrderByEffectiveFromAscIdAsc(Long firmMandiId);

    Optional<WeightDeductionRule> findByFirmMandiIdAndPublicId(Long firmMandiId, UUID publicId);
}
