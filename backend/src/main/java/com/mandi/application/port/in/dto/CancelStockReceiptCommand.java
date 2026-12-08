package com.mandi.application.port.in.dto;

import java.util.UUID;

public record CancelStockReceiptCommand(Long firmId, Long actorUserId, UUID purchaseId, UUID receiptId, String reason) {
}
