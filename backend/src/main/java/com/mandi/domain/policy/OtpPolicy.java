package com.mandi.domain.policy;

import java.time.Duration;
import java.time.Instant;

/**
 * OTP rules (PRD 4.1, db/migration/V1_01__identity.sql): 6 digits, valid 10 minutes, single use,
 * at most 5 wrong attempts, 30 seconds between sends, at most 5 per mobile per hour.
 * The OTP itself is never stored or logged, only its hash.
 */
public final class OtpPolicy {

    public static final int CODE_LENGTH = 6;
    public static final Duration VALIDITY = Duration.ofMinutes(10);
    public static final int MAX_WRONG_ATTEMPTS = 5;
    public static final Duration RESEND_GAP = Duration.ofSeconds(30);
    public static final int MAX_SENDS_PER_HOUR = 5;
    public static final Duration SEND_WINDOW = Duration.ofHours(1);

    private OtpPolicy() {
    }

    /** Seconds still to wait before another OTP may be sent to the same mobile; 0 = now. */
    public static long secondsUntilNextSend(Instant lastSentAt, Instant now) {
        if (lastSentAt == null) {
            return 0;
        }
        long millisLeft = Duration.between(now, lastSentAt.plus(RESEND_GAP)).toMillis();
        return millisLeft <= 0 ? 0 : (millisLeft + 999) / 1000;   // part of a second still means "wait"
    }

    /** True when {@code sentInLastHour} OTPs already used up the hourly allowance. */
    public static boolean hourlyLimitReached(long sentInLastHour) {
        return sentInLastHour >= MAX_SENDS_PER_HOUR;
    }

    /** A 6-digit code is exactly six ASCII digits; anything else is wrong without a lookup. */
    public static boolean looksLikeACode(String code) {
        return code != null && code.length() == CODE_LENGTH && code.chars().allMatch(c -> c >= '0' && c <= '9');
    }
}
