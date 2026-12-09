package com.mandi.application.port.in.dto;

import java.util.UUID;

/** {@code godownId}, {@code cropId}: optional filters on the holdings (null = all). */
public record StockQuery(Long firmId, Long actorUserId, UUID godownId, UUID cropId) {
}
