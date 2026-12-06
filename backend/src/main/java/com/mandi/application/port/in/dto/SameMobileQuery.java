package com.mandi.application.port.in.dto;

import java.util.UUID;

/** @param exceptPartyId the party being edited, left out of the answer; null when adding */
public record SameMobileQuery(Long actorUserId, Long firmId, String mobile, UUID exceptPartyId) {
}
