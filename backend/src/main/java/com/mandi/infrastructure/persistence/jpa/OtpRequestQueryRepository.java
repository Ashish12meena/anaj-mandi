package com.mandi.infrastructure.persistence.jpa;

import java.time.Instant;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.mandi.domain.entity.identity.OtpRequest;
import com.mandi.domain.enums.OtpPurpose;

/** Reads from {@code otp_requests} (index otp_requests_mobile_sent_ix). */
public interface OtpRequestQueryRepository extends Repository<OtpRequest, Long> {

    /** Locked, so two taps on "Verify" cannot both use the same code. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<OtpRequest> findFirstByMobileAndPurposeAndUsedAtIsNullOrderBySentAtDesc(String mobile, OtpPurpose purpose);

    @Query("select max(o.sentAt) from OtpRequest o where o.mobile = :mobile")
    Optional<Instant> findLastSentAt(@Param("mobile") String mobile);

    long countByMobileAndSentAtAfter(String mobile, Instant since);
}
