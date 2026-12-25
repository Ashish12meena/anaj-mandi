package com.mandi.infrastructure.persistence.jpa;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.firm.FirmRole;

/** Reads and writes {@code firm_roles} with their ticks ({@code firm_role_permissions}). */
public interface FirmRoleCommandRepository extends JpaRepository<FirmRole, Long> {

    List<FirmRole> findByFirmIdOrderByIdAsc(Long firmId);

    Optional<FirmRole> findByFirmIdAndPublicId(Long firmId, UUID publicId);

    Optional<FirmRole> findByFirmIdAndStarterKey(Long firmId, String starterKey);
}
