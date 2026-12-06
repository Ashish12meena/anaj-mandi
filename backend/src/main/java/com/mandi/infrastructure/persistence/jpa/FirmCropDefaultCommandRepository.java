package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.settings.FirmCropDefault;

/** Writes to {@code firm_crop_defaults}. */
public interface FirmCropDefaultCommandRepository extends JpaRepository<FirmCropDefault, Long> {
}
