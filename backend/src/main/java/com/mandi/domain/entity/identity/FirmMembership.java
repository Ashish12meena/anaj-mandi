package com.mandi.domain.entity.identity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.mandi.domain.entity.base.AuditableEntity;
import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.MembershipStatus;
import com.mandi.domain.enums.Permission;

/**
 * A user's access to a firm, with role owner/staff and invite status (PRD 4.6), and for staff
 * their own ticked permissions (docs/permissions-plan.md): owners have everything and no ticks.
 *
 * <p>Tables {@code firm_memberships} and {@code firm_membership_permissions} - db/migration/V1_02__firm.sql. The database enforces that file's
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

    /** The role whose ticks were last applied; null for owners and "No role". */
    @Column(name = "firm_role_id")
    private Long firmRoleId;

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @ElementCollection
    @CollectionTable(name = "firm_membership_permissions", joinColumns = @JoinColumn(name = "firm_membership_id"))
    @Convert(converter = Permission.JpaConverter.class)
    @Column(name = "permission_key", nullable = false)
    private Set<Permission> permissions = new HashSet<>();

    /** A copy of a staff member's ticks; empty for an owner (who has everything, see {@code FirmAccess}). */
    public Set<Permission> getPermissions() {
        return permissions.isEmpty() ? EnumSet.noneOf(Permission.class) : EnumSet.copyOf(permissions);
    }

    /** Replaces the ticks; the caller has checked them ({@link Permission#missingRequirements}). */
    public void setPermissions(Collection<Permission> ticks) {
        permissions.clear();
        permissions.addAll(ticks);
    }
}
