package com.mandi.domain.policy;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MobileNumberTest {

    @ParameterizedTest
    @ValueSource(strings = {"9876543210", "98765 43210", "+91 98765 43210", "+91-98765-43210", "919876543210",
            "098765 43210", " (+91) 98765 43210 "})
    void commonWaysOfTypingAnIndianMobileBecomeOneFormat(String typed) {
        assertThat(MobileNumber.normalise(typed)).contains("+919876543210");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "12345", "5876543210", "98765432101", "+44 7700 900123", "98765abc43210",
            "0091 98765 43210"})
    void anythingElseIsRefused(String typed) {
        assertThat(MobileNumber.normalise(typed)).isEmpty();
    }

    @org.junit.jupiter.api.Test
    void nullIsRefused() {
        assertThat(MobileNumber.normalise(null)).isEmpty();
    }

    @org.junit.jupiter.api.Test
    void maskedShowsOnlyTheLastFourDigits() {
        assertThat(MobileNumber.masked("+919876543210")).isEqualTo("+91 ******3210");
    }
}
