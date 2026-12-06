package com.mandi.application.port.in.dto;

import java.time.Instant;

/**
 * Proof that the OTP was verified: kept in the server-side session, never sent to the browser.
 *
 * @param userId     internal id of the user whose password may be reset
 * @param validUntil the new password must be set before this
 */
public record PasswordResetTicketResult(Long userId, Instant validUntil) {
}
