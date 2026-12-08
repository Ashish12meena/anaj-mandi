package com.mandi.application.port.in.dto;

import java.util.UUID;

public record FarmerStatementQuery(Long firmId, Long actorUserId, UUID farmerId) {
}
