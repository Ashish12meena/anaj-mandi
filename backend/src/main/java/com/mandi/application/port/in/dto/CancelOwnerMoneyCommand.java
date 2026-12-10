package com.mandi.application.port.in.dto;

import java.util.UUID;

public record CancelOwnerMoneyCommand(Long firmId, Long actorUserId, UUID entryId, String reason) {
}
