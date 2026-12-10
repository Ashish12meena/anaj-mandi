package com.mandi.application.service.identity;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.dto.OtpSentResult;
import com.mandi.application.port.out.OtpRepositoryPort;
import com.mandi.application.port.out.PasswordHasherPort;
import com.mandi.application.port.out.SmsPort;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.identity.OtpRequest;
import com.mandi.domain.enums.OtpPurpose;
import com.mandi.domain.policy.MobileNumber;
import com.mandi.domain.policy.OtpPolicy;
import com.mandi.infrastructure.config.properties.AppProperties;

/**
 * Issues and checks OTPs (PRD 4.1, {@link OtpPolicy}). Issue and check run inside the
 * caller's transaction; the SMS goes out only after it has committed ({@link #send}).
 * The code itself is never stored, only its hash.
 *
 * <p>Development: with {@code app.otp.fixed-code} set (application-dev.yaml), every code is that
 * fixed code, so testers need no SMS. The app refuses to start with a fixed code and a real SMS
 * provider ({@code OtpSafetyCheck}).
 */
@Component
class OtpIssuer {

    /** What checking a typed code found. Anything but {@code OK} is an error for the user. */
    enum Check { OK, WRONG, EXPIRED, TOO_MANY_ATTEMPTS }

    /** An OTP stored but not sent yet. Holds the code only until {@link #send}; never log it. */
    record Issued(String mobile, String code) {
        @Override
        public String toString() {
            return "Issued[mobile=" + MobileNumber.masked(mobile) + "]";
        }
    }

    private static final SecureRandom RANDOM = new SecureRandom();

    private final OtpRepositoryPort otps;
    private final PasswordHasherPort hasher;
    private final SmsPort sms;
    private final Clock clock;
    /** Null = random codes (always, with a real SMS provider). */
    private final String fixedCode;

    OtpIssuer(OtpRepositoryPort otps, PasswordHasherPort hasher, SmsPort sms, Clock clock, AppProperties properties) {
        this.otps = otps;
        this.hasher = hasher;
        this.sms = sms;
        this.clock = clock;
        this.fixedCode = properties.fixedOtpCode();
    }

    private String newCode() {
        return fixedCode != null ? fixedCode
                : String.format("%0" + OtpPolicy.CODE_LENGTH + "d", RANDOM.nextInt(1_000_000));
    }

    /** Checks the send limits (30 s gap, 5 per hour) and stores a new OTP's hash. */
    @Transactional(propagation = Propagation.MANDATORY)
    Issued issue(String mobile, Long userId, OtpPurpose purpose) {
        Instant now = clock.instant();
        if (OtpPolicy.secondsUntilNextSend(otps.findLastSentAt(mobile).orElse(null), now) > 0) {
            throw ApiException.of(MandiErrorCode.OTP_RESEND_TOO_SOON);
        }
        if (OtpPolicy.hourlyLimitReached(otps.countSentSince(mobile, now.minus(OtpPolicy.SEND_WINDOW)))) {
            throw ApiException.of(MandiErrorCode.OTP_LIMIT_REACHED);
        }
        String code = newCode();
        otps.save(OtpRequest.issue(mobile, userId, purpose, hasher.hash(code), now));
        return new Issued(mobile, code);
    }

    /** Sends a stored OTP. Call after the transaction that stored it has committed. */
    OtpSentResult send(Issued issued) {
        try {
            sms.sendOtp(issued.mobile(), issued.code());
        } catch (RuntimeException e) {
            throw ApiException.of(MandiErrorCode.DEPENDENCY_FAILURE, e);
        }
        return new OtpSentResult(MobileNumber.masked(issued.mobile()), OtpPolicy.RESEND_GAP.toSeconds(),
                OtpPolicy.VALIDITY.toSeconds());
    }

    /**
     * Checks a typed code against the newest unused OTP for this mobile and purpose. A wrong
     * code uses up one attempt; the right one marks the OTP used. The caller's transaction must
     * commit either way, so a wrong attempt is never forgotten: return, don't throw.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    Check check(String mobile, OtpPurpose purpose, String code) {
        return check(mobile, purpose, code, null);
    }

    /**
     * As {@link #check(String, OtpPurpose, String)}, for a code sent on behalf of one account: a code
     * another account asked for (e.g. two people moving to the same new number) counts as none.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    Check check(String mobile, OtpPurpose purpose, String code, Long forUserId) {
        Optional<OtpRequest> latest = otps.findLatestUnused(mobile, purpose);
        if (latest.isEmpty() || (forUserId != null && !forUserId.equals(latest.get().getUserId()))) {
            return Check.EXPIRED;
        }
        OtpRequest otp = latest.get();
        Instant now = clock.instant();
        if (otp.isExpired(now)) {
            return Check.EXPIRED;
        }
        if (otp.hasNoAttemptsLeft()) {
            return Check.TOO_MANY_ATTEMPTS;
        }
        if (!OtpPolicy.looksLikeACode(code) || !hasher.matches(code, otp.getCodeHash())) {
            otp.recordWrongAttempt();
            otps.save(otp);
            return otp.hasNoAttemptsLeft() ? Check.TOO_MANY_ATTEMPTS : Check.WRONG;
        }
        otp.markUsed(now);
        otps.save(otp);
        return Check.OK;
    }

    static ApiException toError(Check check) {
        return switch (check) {
            case WRONG -> ApiException.of(MandiErrorCode.OTP_INVALID);
            case EXPIRED -> ApiException.of(MandiErrorCode.OTP_EXPIRED);
            case TOO_MANY_ATTEMPTS -> ApiException.of(MandiErrorCode.OTP_TOO_MANY_ATTEMPTS);
            case OK -> throw new IllegalArgumentException("OK is not an error");
        };
    }
}
