package com.mandi.application.port.in.dto;

import java.time.Instant;

/**
 * {@code userId} and {@code ticketValidUntil} come from the verified ticket in the session,
 * never from the request; both are null when no code was verified.
 */
public record ResetPasswordCommand(Long userId, Instant ticketValidUntil, String newPassword) {
}
