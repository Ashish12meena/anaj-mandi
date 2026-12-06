package com.mandi.application.port.in.dto;

import com.mandi.domain.enums.PartyType;

public record PartiesQuery(Long actorUserId, Long firmId, PartyType type) {
}
