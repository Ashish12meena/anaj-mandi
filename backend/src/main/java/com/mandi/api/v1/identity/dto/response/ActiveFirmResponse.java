package com.mandi.api.v1.identity.dto.response;

import java.util.UUID;

import com.mandi.domain.enums.MembershipRole;

public record ActiveFirmResponse(UUID id, String name, MembershipRole role) {
}
