package com.mandi.api.v1.identity.dto.response;

import java.util.UUID;

import com.mandi.domain.enums.MembershipRole;

public record MyFirmResponse(UUID id, String name, String city, MembershipRole role) {
}
