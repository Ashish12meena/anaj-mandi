package com.mandi.domain.entity.identity;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;

import com.mandi.domain.entity.base.BaseEntity;
import com.mandi.domain.enums.OtpPurpose;

/**
 * One OTP sent by SMS. Only the hash is stored; 10-minute validity, single use, max 5 attempts (PRD 4.1).
 *
 * <p>Table {@code otp_requests} - sql/v1/01_identity.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "otp_requests")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class OtpRequest extends BaseEntity {

    @Column(name = "mobile", nullable = false)
    private String mobile;

    @Column(name = "user_id")
    private Long userId;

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

    @PrePersist
    protected void onCreateOtpRequest() {
        Instant now = Instant.now();
        if (sentAt == null) {
            sentAt = now;
        }
    }
}
