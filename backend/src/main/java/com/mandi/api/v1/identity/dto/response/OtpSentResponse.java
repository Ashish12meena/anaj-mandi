package com.mandi.api.v1.identity.dto.response;

/** "Code sent to +91 ******3210"; "Send again" after {@code resendAfterSeconds}. */
public record OtpSentResponse(String maskedMobile, long resendAfterSeconds, long expiresInSeconds) {
}
