package com.mandi.infrastructure.config.properties;

import java.time.ZoneId;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code app.*} settings (application.yaml). A record with no logic: this package is
 * the one part of {@code infrastructure} the layers above may import
 * (docs/architecture.md section 4.2). A method that decides something belongs in
 * {@code domain.policy}, not here.
 *
 * @param name             application name shown by {@code /api/v1/system/info}
 * @param businessTimeZone time zone of business dates (Asia/Kolkata)
 * @param sms              how OTP SMS are sent
 * @param otp              OTP settings
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(String name, ZoneId businessTimeZone, Sms sms, Otp otp) {

    /** @param provider {@code log} (development: written to the log, not sent) or a real provider */
    public record Sms(String provider) {
    }

    /**
     * @param fixedCode DEVELOPMENT ONLY: when set (6 digits), every OTP is this code instead of a
     *                  random one, so testers need no SMS. Empty = random codes. The app refuses
     *                  to start with a fixed code and a real SMS provider
     *                  ({@code infrastructure.config.OtpSafetyCheck}).
     */
    public record Otp(String fixedCode) {
    }

    /** The development code, or null when codes are random (unset or blank). */
    public String fixedOtpCode() {
        return otp == null || otp.fixedCode() == null || otp.fixedCode().isBlank() ? null : otp.fixedCode().trim();
    }
}
