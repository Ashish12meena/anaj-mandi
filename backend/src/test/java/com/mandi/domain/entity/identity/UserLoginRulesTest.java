package com.mandi.domain.entity.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.mandi.domain.policy.LoginThrottle;

class UserLoginRulesTest {

    private static final Instant NOW = Instant.parse("2026-12-06T10:00:00Z");

    @Test
    void fifthWrongPasswordBlocksLoginForFifteenMinutes() {
        User user = new User();
        for (int i = 1; i < LoginThrottle.MAX_FAILED_ATTEMPTS; i++) {
            assertThat(user.recordFailedLogin(NOW)).isFalse();
        }
        assertThat(user.recordFailedLogin(NOW)).isTrue();
        assertThat(user.isLoginBlocked(NOW.plusSeconds(14 * 60))).isTrue();
        assertThat(user.isLoginBlocked(NOW.plusSeconds(15 * 60))).isFalse();
        assertThat(user.getFailedLoginCount()).isZero();   // counting starts again after the block
    }

    @Test
    void successfulLoginClearsTheCount() {
        User user = new User();
        user.recordFailedLogin(NOW);
        user.recordFailedLogin(NOW);
        user.recordSuccessfulLogin();
        assertThat(user.getFailedLoginCount()).isZero();
    }

    @Test
    void newPasswordLiftsTheBlock() {
        User user = new User();
        for (int i = 0; i < LoginThrottle.MAX_FAILED_ATTEMPTS; i++) {
            user.recordFailedLogin(NOW);
        }
        user.changePassword("hash");
        assertThat(user.isLoginBlocked(NOW)).isFalse();
    }

    @Test
    void verifiedNeedsAPassword() {
        User user = new User();
        assertThatThrownBy(() -> user.verifyMobile(NOW)).isInstanceOf(IllegalStateException.class);
        user.changePassword("hash");
        user.verifyMobile(NOW);
        assertThat(user.isMobileVerified()).isTrue();
    }
}
