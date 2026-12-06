package com.mandi.application.port.in.dto;

import com.mandi.domain.enums.PartyType;

public record CreatePartyCommand(Long actorUserId, Long firmId, PartyType type, PartyDetailsCommand details) {
}
