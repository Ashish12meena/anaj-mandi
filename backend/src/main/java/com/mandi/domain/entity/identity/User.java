package com.mandi.domain.entity.identity;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;
import java.util.Objects;

import com.mandi.domain.entity.base.BaseEntity;
import com.mandi.domain.enums.Language;
import com.mandi.domain.policy.LoginThrottle;

/**
 * Everyone who can log in: owners, staff, platform administrators. One account per mobile number (PRD 4.1).
 *
 * <p>Table {@code users} - db/migration/V1_01__identity.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Contact details have setters. The fields that decide who may log in (verified mobile,
 * password hash, failed logins, block) change only through the methods below.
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

    @Setter(AccessLevel.NONE)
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

    @Setter(AccessLevel.NONE)
    @Column(name = "password_hash")
    private String passwordHash;

    @Convert(converter = Language.JpaConverter.class)
    @Column(name = "preferred_language", nullable = false)
    private Language preferredLanguage = Language.EN;

    @Setter(AccessLevel.NONE)
    @Column(name = "failed_login_count", nullable = false)
    private Integer failedLoginCount = 0;

    @Setter(AccessLevel.NONE)
    @Column(name = "login_blocked_until")
    private Instant loginBlockedUntil;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public boolean isMobileVerified() {
        return mobileVerifiedAt != null;
    }

    /** The OTP sent to the mobile number was entered: the account can now log in (PRD 4.1). */
    public void verifyMobile(Instant now) {
        if (passwordHash == null) {
            throw new IllegalStateException("A verified user must have a password");
        }
        if (mobileVerifiedAt == null) {
            mobileVerifiedAt = Objects.requireNonNull(now, "now");
        }
    }

    /** Sets a new password hash (never the password) and lifts any login block. */
    public void changePassword(String newPasswordHash) {
        passwordHash = Objects.requireNonNull(newPasswordHash, "newPasswordHash");
        clearFailedLogins();
    }

    public boolean isLoginBlocked(Instant now) {
        return loginBlockedUntil != null && now.isBefore(loginBlockedUntil);
    }

    /**
     * One more wrong password. Returns true when this attempt blocks login for
     * {@link LoginThrottle#BLOCK_DURATION}; the count then starts again.
     */
    public boolean recordFailedLogin(Instant now) {
        failedLoginCount++;
        if (failedLoginCount >= LoginThrottle.MAX_FAILED_ATTEMPTS) {
            loginBlockedUntil = now.plus(LoginThrottle.BLOCK_DURATION);
            failedLoginCount = 0;
            return true;
        }
        return false;
    }

    public void recordSuccessfulLogin() {
        clearFailedLogins();
    }

    private void clearFailedLogins() {
        failedLoginCount = 0;
        loginBlockedUntil = null;
    }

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
