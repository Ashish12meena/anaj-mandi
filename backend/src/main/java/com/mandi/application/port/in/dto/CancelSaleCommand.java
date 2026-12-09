package com.mandi.application.port.in.dto;

import java.util.UUID;

public record CancelSaleCommand(Long firmId, Long actorUserId, UUID saleId, String reason) {
}
