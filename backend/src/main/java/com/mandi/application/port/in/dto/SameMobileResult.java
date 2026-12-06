package com.mandi.application.port.in.dto;

import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.PartyType;

/** Empty when the number is not a valid mobile number or nobody uses it. */
public record SameMobileResult(List<Match> parties) {

    public record Match(UUID id, PartyType type, String name, String villageCity, boolean isActive) {
    }
}
