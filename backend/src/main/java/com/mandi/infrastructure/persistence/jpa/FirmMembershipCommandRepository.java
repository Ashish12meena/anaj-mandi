package com.mandi.infrastructure.persistence.jpa;

import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mandi.domain.entity.identity.FirmMembership;
import com.mandi.domain.enums.MembershipStatus;

/** Writes to {@code firm_memberships}. */
public interface FirmMembershipCommandRepository extends JpaRepository<FirmMembership, Long> {

    @Modifying
    @Query("update FirmMembership m set m.lastActiveAt = :at where m.firmId = :firmId and m.userId = :userId")
    int touch(@Param("firmId") Long firmId, @Param("userId") Long userId, @Param("at") Instant at);

    @Modifying
    @Query("""
            update FirmMembership m set m.status = :to, m.updatedBy = :userId, m.updatedAt = :at
            where m.userId = :userId and m.status = :from""")
    int changeStatus(@Param("userId") Long userId, @Param("from") MembershipStatus from,
                     @Param("to") MembershipStatus to, @Param("at") Instant at);
}
