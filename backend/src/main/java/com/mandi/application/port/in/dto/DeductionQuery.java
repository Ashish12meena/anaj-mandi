package com.mandi.application.port.in.dto;

import java.util.UUID;

public record DeductionQuery(Long firmId, Long actorUserId, UUID deductionId) {
}
