package com.mandi.infrastructure.persistence.jpa;

import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mandi.domain.entity.identity.FirmMembership;

/** Writes to {@code firm_memberships}. */
public interface FirmMembershipCommandRepository extends JpaRepository<FirmMembership, Long> {

    @Modifying
    @Query("update FirmMembership m set m.lastActiveAt = :at where m.firmId = :firmId and m.userId = :userId")
    int touch(@Param("firmId") Long firmId, @Param("userId") Long userId, @Param("at") Instant at);
}
