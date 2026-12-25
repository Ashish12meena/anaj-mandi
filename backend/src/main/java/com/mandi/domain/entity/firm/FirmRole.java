package com.mandi.domain.entity.firm;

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

import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.mandi.domain.entity.base.AuditableEntity;
import com.mandi.domain.enums.Permission;

/**
 * A saved set of ticks ("Staff", "Buying agent"), docs/permissions-plan.md. Choosing a role for a
 * staff member copies these ticks onto the member; changing the role later does not change them.
 *
 * <p>Tables {@code firm_roles} and {@code firm_role_permissions} - db/migration/V1_02__firm.sql.
 */
@Entity
@Table(name = "firm_roles")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class FirmRole extends AuditableEntity {

    @ToString.Include
    @Setter(AccessLevel.NONE)
    @Column(name = "public_id", nullable = false, updatable = false)
    private UUID publicId = UUID.randomUUID();

    @Column(name = "firm_id", nullable = false)
    private Long firmId;

    @ToString.Include
    @Column(name = "name", nullable = false)
    private String name;

    /** Marks the four starter roles ({@code StarterRoles}); kept after a rename. Null for roles the owner added. */
    @Setter(AccessLevel.NONE)
    @Column(name = "starter_key", updatable = false)
    private String starterKey;

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @ElementCollection
    @CollectionTable(name = "firm_role_permissions", joinColumns = @JoinColumn(name = "firm_role_id"))
    @Convert(converter = Permission.JpaConverter.class)
    @Column(name = "permission_key", nullable = false)
    private Set<Permission> permissions = new HashSet<>();

    /** A new starter role: its key and English name. */
    public static FirmRole starter(Long firmId, String starterKey, String nameEn) {
        FirmRole role = new FirmRole();
        role.firmId = firmId;
        role.starterKey = starterKey;
        role.name = nameEn;
        return role;
    }

    /** A copy of the role's ticks. */
    public Set<Permission> getPermissions() {
        return permissions.isEmpty() ? EnumSet.noneOf(Permission.class) : EnumSet.copyOf(permissions);
    }

    /** Replaces the ticks; the caller has checked them ({@link Permission#missingRequirements}). */
    public void setPermissions(Collection<Permission> ticks) {
        permissions.clear();
        permissions.addAll(ticks);
    }
}
