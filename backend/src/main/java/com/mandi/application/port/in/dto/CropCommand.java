package com.mandi.application.port.in.dto;

import java.util.UUID;

/** An action on one crop that needs nothing else (deactivate, reactivate). */
public record CropCommand(Long actorUserId, Long firmId, UUID cropId) {
}
