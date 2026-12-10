package com.mandi.application.port.in.dto;

import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.Language;

/**
 * The logged-in user as the app needs it after login.
 *
 * <p>{@code email}, {@code alternateMobile}, {@code city}, {@code state} and {@code address} are contact
 * details only; null when not given.
 *
 * @param firms        firms the user can open, most recently used first
 * @param activeFirmId public id of the active firm; null when none is chosen yet (or none exists)
 */
public record CurrentUserResult(String name, String mobile, String email, String alternateMobile, String city, String state,
                                String address, Language preferredLanguage, List<UserFirmResult> firms, UUID activeFirmId) {
}
