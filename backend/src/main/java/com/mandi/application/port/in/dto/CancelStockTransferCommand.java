package com.mandi.application.port.in.dto;

import java.util.UUID;

public record CancelStockTransferCommand(Long firmId, Long actorUserId, UUID transferId, String reason) {
}
