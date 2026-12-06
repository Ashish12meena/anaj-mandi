package com.mandi.application.port.in.dto;

import java.util.UUID;

import com.mandi.domain.enums.PartyType;

public record UpdatePartyCommand(Long actorUserId, Long firmId, PartyType type, UUID partyId, PartyDetailsCommand details) {
}
