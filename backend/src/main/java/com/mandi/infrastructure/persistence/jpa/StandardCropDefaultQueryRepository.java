package com.mandi.infrastructure.persistence.jpa;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

import com.mandi.domain.entity.masters.StandardCropDefault;

/** Reads from {@code standard_crop_defaults}: a mandi's standard settings, copied into new firms. */
public interface StandardCropDefaultQueryRepository extends Repository<StandardCropDefault, Long> {

    List<StandardCropDefault> findByMandiIdAndIsActiveTrueOrderByIdAsc(Long mandiId);

    List<StandardCropDefault> findByMandiIdAndChangedInVersionGreaterThanOrderByIdAsc(Long mandiId, Integer version);

    Optional<StandardCropDefault> findByMandiIdAndPublicIdAndIsActiveTrue(Long mandiId, UUID publicId);
}
