package com.mandi.infrastructure.persistence.jpa;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

import com.mandi.domain.entity.settings.RoundingRule;

/** Reads from {@code rounding_rules}. */
public interface RoundingRuleQueryRepository extends Repository<RoundingRule, Long> {

    List<RoundingRule> findByFirmMandiIdOrderByTargetAscEffectiveFromAscIdAsc(Long firmMandiId);

    Optional<RoundingRule> findByFirmMandiIdAndPublicId(Long firmMandiId, UUID publicId);
}
