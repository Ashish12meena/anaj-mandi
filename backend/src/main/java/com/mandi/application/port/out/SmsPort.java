package com.mandi.application.port.out;

/**
 * Sends SMS (Tech Stack 8). Called only after the transaction that stored the OTP has
 * committed (docs/architecture.md 4.3), so a slow provider never holds a row lock.
 */
public interface SmsPort {

    /** Sends {@code code} to {@code mobile} ({@code +919876543210}). Throws if the provider fails. */
    void sendOtp(String mobile, String code);
}
