package com.mandi.infrastructure.persistence.jpa;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

import com.mandi.domain.entity.masters.Mandi;

/** Reads from {@code mandis}. */
public interface MandiQueryRepository extends Repository<Mandi, Long> {

    List<Mandi> findByIsActiveTrueOrderByNameEnAscIdAsc();

    Optional<Mandi> findByPublicIdAndIsActiveTrue(UUID publicId);

    Optional<Mandi> findFirstByIsAppDefaultTrueAndIsActiveTrue();


    Optional<Mandi> findByPublicId(UUID publicId);

    List<Mandi> findByIdIn(Collection<Long> ids);
}
