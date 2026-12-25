package com.mandi.application.port.in.dto;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.mandi.domain.enums.Language;
import com.mandi.domain.enums.Permission;

/**
 * The logged-in user as the app needs it after login.
 *
 * <p>{@code email}, {@code alternateMobile}, {@code city}, {@code state} and {@code address} are contact
 * details only; null when not given.
 *
 * @param firms        firms the user can open, most recently used first
 * @param activeFirmId public id of the active firm; null when none is chosen yet (or none exists)
 * @param permissions  what the user may do in the active firm (every one for an owner); empty without one
 */
public record CurrentUserResult(String name, String mobile, String email, String alternateMobile, String city, String state,
                                String address, Language preferredLanguage, List<UserFirmResult> firms, UUID activeFirmId,
                                Set<Permission> permissions) {
}
