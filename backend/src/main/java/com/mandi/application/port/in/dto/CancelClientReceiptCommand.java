package com.mandi.application.port.in.dto;

import java.util.UUID;

public record CancelClientReceiptCommand(Long firmId, Long actorUserId, UUID receiptId, String reason) {
}
