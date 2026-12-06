package com.mandi.domain.entity.identity;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;

import com.mandi.domain.entity.base.BaseEntity;
import com.mandi.domain.enums.Language;

/**
 * Everyone who can log in: owners, staff, platform administrators. One account per mobile number (PRD 4.1).
 *
 * <p>Table {@code users} - sql/v1/01_identity.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "users")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class User extends BaseEntity {

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "mobile", nullable = false)
    private String mobile;

    @Column(name = "mobile_verified_at")
    private Instant mobileVerifiedAt;

    @Column(name = "email")
    private String email;

    /** Contact only, not verified; never the same as {@code mobile}. */
    @Column(name = "alternate_mobile")
    private String alternateMobile;

    @Column(name = "city")
    private String city;

    @Column(name = "state")
    private String state;

    @Column(name = "address")
    private String address;

    @Column(name = "password_hash")
    private String passwordHash;

    @Convert(converter = Language.JpaConverter.class)
    @Column(name = "preferred_language", nullable = false)
    private Language preferredLanguage = Language.EN;

    @Column(name = "failed_login_count", nullable = false)
    private Integer failedLoginCount = 0;

    @Column(name = "login_blocked_until")
    private Instant loginBlockedUntil;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreateUser() {
        Instant now = Instant.now();
        if (createdAt == null) {
            createdAt = now;
        }
        if (updatedAt == null) {
            updatedAt = now;
        }
    }

    @PreUpdate
    protected void onUpdateUser() {
        updatedAt = Instant.now();
    }
}
