package com.mandi.api.v1.party.dto.response;

import java.util.List;
import java.util.UUID;

/** Farmers and clients that already use the number; empty when none (or the number is not valid). */
public record SameMobileResponse(List<Match> parties) {

    /** @param type FARMER or CLIENT */
    public record Match(UUID id, String type, String name, String villageCity, boolean isActive) {
    }
}
