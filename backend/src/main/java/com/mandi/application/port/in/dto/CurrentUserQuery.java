package com.mandi.application.port.in.dto;

/** Internal ids from the session: the logged-in user and the active firm (null = none chosen). */
public record CurrentUserQuery(Long userId, Long activeFirmId) {
}
