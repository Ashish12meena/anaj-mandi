package com.mandi.domain.policy;

import java.time.Duration;

/**
 * "Repeated failed login attempts are temporarily blocked" (PRD 4.1).
 *
 * <p>After {@link #MAX_FAILED_ATTEMPTS} wrong passwords in a row, login for that mobile is
 * blocked for {@link #BLOCK_DURATION}, even with the right password. A successful login or
 * a password reset clears the count. Kept on the user row, so it holds across servers.
 */
public final class LoginThrottle {

    public static final int MAX_FAILED_ATTEMPTS = 5;
    public static final Duration BLOCK_DURATION = Duration.ofMinutes(15);

    private LoginThrottle() {
    }
}
