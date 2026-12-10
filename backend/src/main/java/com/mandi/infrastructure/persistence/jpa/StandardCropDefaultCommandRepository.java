package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.masters.StandardCropDefault;

/** Writes StandardCropDefault rows: the platform administrator's standard settings. */
public interface StandardCropDefaultCommandRepository extends JpaRepository<StandardCropDefault, Long> {
}
