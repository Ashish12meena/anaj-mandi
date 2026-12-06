package com.mandi.domain.entity.identity;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;
import java.util.UUID;

import com.mandi.domain.entity.base.AuditableEntity;
import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.MembershipStatus;

/**
 * A user's access to a firm, with role owner/staff and invite status (PRD 4.6).
 *
 * <p>Table {@code firm_memberships} - sql/v1/02_firm.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "firm_memberships")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class FirmMembership extends AuditableEntity {

    @ToString.Include
    @Setter(AccessLevel.NONE)
    @Column(name = "public_id", nullable = false, updatable = false)
    private UUID publicId = UUID.randomUUID();

    @Column(name = "firm_id", nullable = false)
    private Long firmId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Convert(converter = MembershipRole.JpaConverter.class)
    @Column(name = "role", nullable = false)
    private MembershipRole role;

    @Convert(converter = MembershipStatus.JpaConverter.class)
    @Column(name = "status", nullable = false)
    private MembershipStatus status = MembershipStatus.ACTIVE;

    @Column(name = "invited_by")
    private Long invitedBy;

    @Column(name = "invited_at")
    private Instant invitedAt;

    /** Last time this member used this firm; set at most every 5 minutes. Null = never. */
    @Column(name = "last_active_at")
    private Instant lastActiveAt;

}
