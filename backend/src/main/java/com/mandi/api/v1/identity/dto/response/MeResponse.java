package com.mandi.api.v1.identity.dto.response;

import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.Language;

/**
 * The logged-in user. {@code firms} is empty for a new user: the app then opens "Create firm".
 * {@code activeFirmId} is null until a firm is created or chosen.
 */
public record MeResponse(String name, String mobile, String email, Language preferredLanguage,
                         List<MyFirmResponse> firms, UUID activeFirmId) {
}
