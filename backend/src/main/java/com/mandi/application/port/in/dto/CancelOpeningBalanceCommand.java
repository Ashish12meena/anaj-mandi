package com.mandi.application.port.in.dto;

import java.util.UUID;

public record CancelOpeningBalanceCommand(Long actorUserId, Long firmId, UUID entryId, String reason) {
}
