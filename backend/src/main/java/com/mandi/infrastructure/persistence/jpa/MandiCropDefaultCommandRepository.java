package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.settings.MandiCropDefault;

/** Writes to {@code mandi_crop_defaults}. */
public interface MandiCropDefaultCommandRepository extends JpaRepository<MandiCropDefault, Long> {
}
