package com.mandi.application.port.in.dto;

import java.util.UUID;

/** @param clientId null = every client's open bills */
public record ClientOpenBillsQuery(Long firmId, Long actorUserId, UUID clientId) {
}
