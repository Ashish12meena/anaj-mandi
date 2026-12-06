package com.mandi.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.ZoneId;

import org.junit.jupiter.api.Test;

import com.mandi.infrastructure.config.properties.AppProperties;

class OtpSafetyCheckTest {

    private static AppProperties settings(String provider, String fixedCode) {
        return new AppProperties("mandi", ZoneId.of("Asia/Kolkata"),
                new AppProperties.Sms(provider), new AppProperties.Otp(fixedCode));
    }

    @Test
    void fixedCodeWithTheLogProviderIsAllowed() {
        assertThatCode(() -> OtpSafetyCheck.check(settings("log", "123456"))).doesNotThrowAnyException();
    }

    @Test
    void noFixedCodeIsAlwaysAllowed() {
        assertThatCode(() -> OtpSafetyCheck.check(settings("msg91", ""))).doesNotThrowAnyException();
        assertThatCode(() -> OtpSafetyCheck.check(settings("msg91", null))).doesNotThrowAnyException();
        assertThatCode(() -> OtpSafetyCheck.check(new AppProperties("mandi", ZoneId.of("UTC"), null, null)))
                .doesNotThrowAnyException();
    }

    @Test
    void fixedCodeWithARealProviderStopsTheApp() {
        assertThatThrownBy(() -> OtpSafetyCheck.check(settings("msg91", "123456")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("development only");
    }

    @Test
    void fixedCodeMustBeSixDigits() {
        assertThatThrownBy(() -> OtpSafetyCheck.check(settings("log", "12345")))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> OtpSafetyCheck.check(settings("log", "12a456")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void blankFixedCodeMeansRandomCodes() {
        assertThatCode(() -> OtpSafetyCheck.check(settings("msg91", "   "))).doesNotThrowAnyException();
    }
}
