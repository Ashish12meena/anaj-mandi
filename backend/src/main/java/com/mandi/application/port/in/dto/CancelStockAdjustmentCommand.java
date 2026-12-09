package com.mandi.application.port.in.dto;

import java.util.UUID;

public record CancelStockAdjustmentCommand(Long firmId, Long actorUserId, UUID adjustmentId, String reason) {
}
