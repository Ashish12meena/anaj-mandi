package com.mandi.application.port.in.dto;

import java.util.UUID;

public record ClientReceiptQuery(Long firmId, Long actorUserId, UUID receiptId) {
}
