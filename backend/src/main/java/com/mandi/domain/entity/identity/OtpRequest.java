package com.mandi.domain.entity.identity;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.time.Instant;
import java.util.Objects;

import com.mandi.domain.entity.base.BaseEntity;
import com.mandi.domain.enums.OtpPurpose;
import com.mandi.domain.policy.OtpPolicy;

/**
 * One OTP sent by SMS. Only the hash is stored; 10-minute validity, single use, max 5 attempts (PRD 4.1).
 *
 * <p>Table {@code otp_requests} - db/migration/V1_01__identity.sql. No setters: an OTP is created by
 * {@link #issue}, and afterwards only a wrong attempt or its single use changes it.
 */
@Entity
@Table(name = "otp_requests")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class OtpRequest extends BaseEntity {

    @Column(name = "mobile", nullable = false)
    private String mobile;

    @Column(name = "user_id")
    private Long userId;

    @ToString.Include
    @Convert(converter = OtpPurpose.JpaConverter.class)
    @Column(name = "purpose", nullable = false)
    private OtpPurpose purpose;

    @Column(name = "code_hash", nullable = false)
    private String codeHash;

    @Column(name = "sent_at", nullable = false)
    private Instant sentAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "attempt_count", nullable = false)
    private Integer attemptCount = 0;

    @Column(name = "used_at")
    private Instant usedAt;

    /** A new OTP for {@code mobile}, sent now; {@code codeHash} is the hash, never the code. */
    public static OtpRequest issue(String mobile, Long userId, OtpPurpose purpose, String codeHash, Instant now) {
        OtpRequest otp = new OtpRequest();
        otp.mobile = Objects.requireNonNull(mobile, "mobile");
        otp.userId = userId;
        otp.purpose = Objects.requireNonNull(purpose, "purpose");
        otp.codeHash = Objects.requireNonNull(codeHash, "codeHash");
        otp.sentAt = Objects.requireNonNull(now, "now");
        otp.expiresAt = now.plus(OtpPolicy.VALIDITY);
        return otp;
    }

    public boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }

    public boolean isUsed() {
        return usedAt != null;
    }

    /** True once the 5 wrong attempts are used up: the code can no longer be tried. */
    public boolean hasNoAttemptsLeft() {
        return attemptCount >= OtpPolicy.MAX_WRONG_ATTEMPTS;
    }

    public int attemptsLeft() {
        return Math.max(0, OtpPolicy.MAX_WRONG_ATTEMPTS - attemptCount);
    }

    public void recordWrongAttempt() {
        if (hasNoAttemptsLeft()) {
            throw new IllegalStateException("No attempts left on this OTP");
        }
        attemptCount++;
    }

    /** The code was right: it can never be used again. */
    public void markUsed(Instant now) {
        if (isUsed()) {
            throw new IllegalStateException("OTP already used");
        }
        usedAt = Objects.requireNonNull(now, "now");
    }
}
