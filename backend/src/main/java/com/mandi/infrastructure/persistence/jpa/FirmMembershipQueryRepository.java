package com.mandi.infrastructure.persistence.jpa;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.mandi.application.port.out.UserFirmView;
import com.mandi.domain.entity.identity.FirmMembership;
import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.MembershipStatus;
import com.mandi.domain.enums.Permission;

/** Reads from {@code firm_memberships} joined to {@code firms}: the firms a user can open. */
public interface FirmMembershipQueryRepository extends Repository<FirmMembership, Long> {

    @Query("""
            select new com.mandi.application.port.out.UserFirmView(f.id, f.publicId, f.name, f.city, m.role, m.lastActiveAt)
            from FirmMembership m, Firm f
            where f.id = m.firmId and m.userId = :userId and m.status = :status and f.isActive = true
            order by m.lastActiveAt desc nulls last, f.name, f.id""")
    List<UserFirmView> findOpenable(@Param("userId") Long userId, @Param("status") MembershipStatus status);

    @Query("""
            select new com.mandi.application.port.out.UserFirmView(f.id, f.publicId, f.name, f.city, m.role, m.lastActiveAt)
            from FirmMembership m, Firm f
            where f.id = m.firmId and m.userId = :userId and f.publicId = :firmPublicId
              and m.status = :status and f.isActive = true""")
    Optional<UserFirmView> findOpenable(@Param("userId") Long userId, @Param("firmPublicId") UUID firmPublicId,
                                        @Param("status") MembershipStatus status);

    @Query("""
            select m.role from FirmMembership m, Firm f
            where f.id = m.firmId and m.firmId = :firmId and m.userId = :userId
              and m.status = :status and f.isActive = true""")
    Optional<MembershipRole> findRole(@Param("firmId") Long firmId, @Param("userId") Long userId,
                                      @Param("status") MembershipStatus status);

    /** A projection, not the entity: a check made twice in one transaction reads the ticks again. */
    @Query("select p from FirmMembership m join m.permissions p where m.firmId = :firmId and m.userId = :userId")
    List<Permission> findPermissions(@Param("firmId") Long firmId, @Param("userId") Long userId);

    List<FirmMembership> findByFirmIdOrderByIdAsc(Long firmId);

    Optional<FirmMembership> findByFirmIdAndPublicId(Long firmId, UUID publicId);

    Optional<FirmMembership> findByFirmIdAndUserId(Long firmId, Long userId);

    @Query("""
            select count(m) > 0 from FirmMembership m, Firm f
            where f.id = m.firmId and m.userId = :userId and m.status = :status and f.isActive = true""")
    boolean hasStatus(@Param("userId") Long userId, @Param("status") MembershipStatus status);
}
