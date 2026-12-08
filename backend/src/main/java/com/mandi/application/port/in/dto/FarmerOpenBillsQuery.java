package com.mandi.application.port.in.dto;

import java.util.UUID;

/** @param farmerId null = every farmer's open bills */
public record FarmerOpenBillsQuery(Long firmId, Long actorUserId, UUID farmerId) {
}
