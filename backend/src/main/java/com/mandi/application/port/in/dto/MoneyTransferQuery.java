package com.mandi.application.port.in.dto;

import java.util.UUID;

public record MoneyTransferQuery(Long firmId, Long actorUserId, UUID transferId) {
}
