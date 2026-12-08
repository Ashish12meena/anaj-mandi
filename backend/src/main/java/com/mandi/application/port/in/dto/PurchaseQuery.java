package com.mandi.application.port.in.dto;

import java.util.UUID;

public record PurchaseQuery(Long firmId, Long actorUserId, UUID purchaseId) {
}
