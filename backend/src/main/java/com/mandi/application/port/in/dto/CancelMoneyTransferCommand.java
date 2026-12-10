package com.mandi.application.port.in.dto;

import java.util.UUID;

public record CancelMoneyTransferCommand(Long firmId, Long actorUserId, UUID transferId, String reason) {
}
