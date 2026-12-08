package com.mandi.application.port.in.dto;

import java.util.UUID;

public record CancelPurchaseCommand(Long firmId, Long actorUserId, UUID purchaseId, String reason) {
}
