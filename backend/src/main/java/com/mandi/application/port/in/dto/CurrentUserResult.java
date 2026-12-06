package com.mandi.application.port.in.dto;

import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.Language;

/**
 * The logged-in user as the app needs it after login.
 *
 * @param firms        firms the user can open, most recently used first
 * @param activeFirmId public id of the active firm; null when none is chosen yet (or none exists)
 */
public record CurrentUserResult(String name, String mobile, String email, Language preferredLanguage,
                                List<UserFirmResult> firms, UUID activeFirmId) {
}
