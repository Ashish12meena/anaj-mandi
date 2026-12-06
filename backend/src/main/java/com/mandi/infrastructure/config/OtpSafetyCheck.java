package com.mandi.infrastructure.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;

import com.mandi.domain.policy.OtpPolicy;
import com.mandi.infrastructure.config.properties.AppProperties;

/**
 * Stops the app at start-up when the OTP settings are unsafe or wrong:
 *
 * <ul>
 *   <li>a fixed development code ({@code app.otp.fixed-code}) together with a real SMS provider:
 *       every account could then be opened with a code everybody knows;</li>
 *   <li>a fixed code that is not 6 digits: nobody could ever type it.</li>
 * </ul>
 *
 * Switching to real SMS is therefore two lines of YAML: set {@code app.sms.provider} to the
 * provider and remove {@code app.otp.fixed-code}.
 */
@Configuration
public class OtpSafetyCheck {

    private static final Logger log = LoggerFactory.getLogger(OtpSafetyCheck.class);
    static final String DEVELOPMENT_PROVIDER = "log";

    OtpSafetyCheck(AppProperties properties) {
        check(properties);
    }

    static void check(AppProperties properties) {
        String fixed = properties.fixedOtpCode();
        if (fixed == null) {
            return;
        }
        String provider = properties.sms() == null ? null : properties.sms().provider();
        if (!DEVELOPMENT_PROVIDER.equals(provider)) {
            throw new IllegalStateException("app.otp.fixed-code is set while app.sms.provider is '" + provider
                    + "'. A fixed OTP is for development only: remove app.otp.fixed-code (OTP_FIXED_CODE) to use real SMS.");
        }
        if (!OtpPolicy.looksLikeACode(fixed)) {
            throw new IllegalStateException("app.otp.fixed-code must be exactly " + OtpPolicy.CODE_LENGTH + " digits.");
        }
        log.warn("OTP fixed code is ON: every mobile number gets the same development code. Development only.");
    }
}
