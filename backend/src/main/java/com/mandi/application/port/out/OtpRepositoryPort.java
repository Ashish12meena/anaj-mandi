package com.mandi.application.port.out;

import java.time.Instant;
import java.util.Optional;

import com.mandi.domain.entity.identity.OtpRequest;
import com.mandi.domain.enums.OtpPurpose;

/** OTPs sent by SMS (db/migration/V1_01__identity.sql). Only hashes are stored. */
public interface OtpRepositoryPort {

    OtpRequest save(OtpRequest otp);

    /** The newest OTP not yet used for this mobile and purpose; older ones no longer count. */
    Optional<OtpRequest> findLatestUnused(String mobile, OtpPurpose purpose);

    /** When the last OTP (any purpose) was sent to this mobile. */
    Optional<Instant> findLastSentAt(String mobile);

    /** OTPs (any purpose) sent to this mobile since {@code since}. */
    long countSentSince(String mobile, Instant since);
}
