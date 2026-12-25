package com.mandi.api.v1.identity.dto.response;

import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.Language;

/**
 * The logged-in user. Email, alternate mobile, city, state and address are contact details only (null
 * when not given). {@code firms} is empty for a new user: the app then opens "Create firm".
 * {@code activeFirmId} is null until a firm is created or chosen. {@code permissions}: what the user
 * may do in the active firm ({@code purchase.cancel}), every one for an owner.
 */
public record MeResponse(String name, String mobile, String email, String alternateMobile, String city, String state,
                         String address, Language preferredLanguage, List<MyFirmResponse> firms, UUID activeFirmId,
                         List<String> permissions) {
}
