package com.mandi.application.port.in.dto;

import java.util.UUID;

public record CancelBagCorrectionCommand(Long firmId, Long actorUserId, UUID correctionId, String reason) {
}
