package com.mandi.application.port.in.dto;

import java.util.UUID;

import com.mandi.domain.enums.PartyType;

public record PartyCommand(Long actorUserId, Long firmId, PartyType type, UUID partyId) {
}
