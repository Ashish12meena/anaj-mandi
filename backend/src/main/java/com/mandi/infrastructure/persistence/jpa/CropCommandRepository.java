package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.masters.Crop;

/** Writes to {@code crops} (a firm writes only its own rows). */
public interface CropCommandRepository extends JpaRepository<Crop, Long> {
}
