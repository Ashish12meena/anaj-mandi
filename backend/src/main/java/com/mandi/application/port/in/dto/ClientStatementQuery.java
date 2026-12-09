package com.mandi.application.port.in.dto;

import java.util.UUID;

public record ClientStatementQuery(Long firmId, Long actorUserId, UUID clientId) {
}
