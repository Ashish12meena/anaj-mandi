package com.mandi.application.port.in.dto;

/**
 * A user has just logged in. The controller puts the two internal ids in the session; only
 * {@code user} goes to the browser.
 *
 * @param activeFirmId internal id of the firm to open (most recently used); null if none
 */
public record SignedInResult(Long userId, Long activeFirmId, CurrentUserResult user) {
}
