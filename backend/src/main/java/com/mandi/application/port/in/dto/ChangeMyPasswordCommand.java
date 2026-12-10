package com.mandi.application.port.in.dto;

/** @param keepSessionId the session this request came in on; it stays signed in, every other one ends */
public record ChangeMyPasswordCommand(long userId, String currentPassword, String newPassword, String keepSessionId) {
}
