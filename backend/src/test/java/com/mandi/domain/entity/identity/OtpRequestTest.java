package com.mandi.domain.entity.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.mandi.domain.enums.OtpPurpose;

class OtpRequestTest {

    private static final Instant SENT = Instant.parse("2026-12-06T10:00:00Z");

    private static OtpRequest otp() {
        return OtpRequest.issue("+919876543210", 1L, OtpPurpose.REGISTER, "hash", SENT);
    }

    @Test
    void validForTenMinutes() {
        assertThat(otp().isExpired(SENT.plusSeconds(599))).isFalse();
        assertThat(otp().isExpired(SENT.plusSeconds(600))).isTrue();
    }

    @Test
    void fiveWrongAttemptsUseItUp() {
        OtpRequest otp = otp();
        for (int i = 0; i < 5; i++) {
            otp.recordWrongAttempt();
        }
        assertThat(otp.hasNoAttemptsLeft()).isTrue();
        assertThatThrownBy(otp::recordWrongAttempt).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void usedOnlyOnce() {
        OtpRequest otp = otp();
        otp.markUsed(SENT.plusSeconds(5));
        assertThat(otp.isUsed()).isTrue();
        assertThatThrownBy(() -> otp.markUsed(SENT.plusSeconds(6))).isInstanceOf(IllegalStateException.class);
    }
}
