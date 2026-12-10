package com.mandi.application.port.in.dto;

import java.util.UUID;

public record OwnerMoneyQuery(Long firmId, Long actorUserId, UUID entryId) {
}
