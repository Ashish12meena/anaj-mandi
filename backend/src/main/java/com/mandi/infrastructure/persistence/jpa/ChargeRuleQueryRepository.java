package com.mandi.infrastructure.persistence.jpa;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

import com.mandi.domain.entity.settings.ChargeRule;

/** Reads from {@code charge_rules}. */
public interface ChargeRuleQueryRepository extends Repository<ChargeRule, Long> {

    List<ChargeRule> findByFirmMandiIdOrderByAppliesToAscSortOrderAscEffectiveFromAscIdAsc(Long firmMandiId);

    Optional<ChargeRule> findByFirmMandiIdAndPublicId(Long firmMandiId, UUID publicId);
}
