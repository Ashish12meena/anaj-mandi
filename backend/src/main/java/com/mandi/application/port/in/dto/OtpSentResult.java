package com.mandi.application.port.in.dto;

/**
 * An OTP was sent.
 *
 * @param maskedMobile        e.g. {@code +91 ******3210}
 * @param resendAfterSeconds  when "Send again" may be used
 * @param expiresInSeconds    how long the code is valid
 */
public record OtpSentResult(String maskedMobile, long resendAfterSeconds, long expiresInSeconds) {
}
