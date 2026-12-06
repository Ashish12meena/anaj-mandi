package com.mandi.domain.policy;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.Test;

class OtpPolicyTest {

    private static final Instant SENT = Instant.parse("2026-12-06T10:00:00Z");

    @Test
    void anotherCodeOnlyAfterThirtySeconds() {
        assertThat(OtpPolicy.secondsUntilNextSend(null, SENT)).isZero();
        assertThat(OtpPolicy.secondsUntilNextSend(SENT, SENT)).isEqualTo(30);
        assertThat(OtpPolicy.secondsUntilNextSend(SENT, SENT.plusSeconds(29))).isEqualTo(1);
        assertThat(OtpPolicy.secondsUntilNextSend(SENT, SENT.plusMillis(29_500))).isEqualTo(1);
        assertThat(OtpPolicy.secondsUntilNextSend(SENT, SENT.plusSeconds(30))).isZero();
    }

    @Test
    void fivePerHour() {
        assertThat(OtpPolicy.hourlyLimitReached(4)).isFalse();
        assertThat(OtpPolicy.hourlyLimitReached(5)).isTrue();
    }

    @Test
    void aCodeIsSixDigits() {
        assertThat(OtpPolicy.looksLikeACode("012345")).isTrue();
        assertThat(OtpPolicy.looksLikeACode("12345")).isFalse();
        assertThat(OtpPolicy.looksLikeACode("1234567")).isFalse();
        assertThat(OtpPolicy.looksLikeACode("12 345")).isFalse();
        assertThat(OtpPolicy.looksLikeACode("१२३४५६")).isFalse();   // Devanagari digits are not ASCII digits
        assertThat(OtpPolicy.looksLikeACode(null)).isFalse();
    }
}
