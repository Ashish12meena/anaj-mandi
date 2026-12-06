package com.mandi.api.v1.party.dto.response;

import java.util.List;

/** By name, active and deactivated together. */
public record PartyListResponse(List<PartyResponse> parties) {
}
