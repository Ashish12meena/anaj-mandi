package com.mandi.application.port.in.dto;

import java.util.UUID;

/** An action on one godown that needs nothing else (make default, deactivate, reactivate). */
public record GodownCommand(Long actorUserId, Long firmId, UUID godownId) {
}
