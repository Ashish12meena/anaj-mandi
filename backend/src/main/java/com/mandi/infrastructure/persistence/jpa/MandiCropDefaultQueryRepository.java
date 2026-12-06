package com.mandi.infrastructure.persistence.jpa;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

import com.mandi.domain.entity.settings.MandiCropDefault;

/** Reads from {@code mandi_crop_defaults}. */
public interface MandiCropDefaultQueryRepository extends Repository<MandiCropDefault, Long> {

    List<MandiCropDefault> findByFirmMandiIdOrderByCropIdAscEffectiveFromAscIdAsc(Long firmMandiId);

    Optional<MandiCropDefault> findByFirmMandiIdAndPublicId(Long firmMandiId, UUID publicId);
}
