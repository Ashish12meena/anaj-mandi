package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mandi.domain.entity.identity.PlatformAdmin;

/** Reads and writes {@code platform_admins}. */
public interface PlatformAdminCommandRepository extends JpaRepository<PlatformAdmin, Long> {

    @Query("select count(a) > 0 from PlatformAdmin a where a.userId = :userId and a.isActive = true")
    boolean isActiveAdmin(@Param("userId") Long userId);
}
