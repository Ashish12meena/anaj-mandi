package com.mandi.application.port.in.dto;

import java.util.UUID;

/**
 * An action on one of the firm's mandis.
 */
public record FirmMandiCommand(
        Long actorUserId,
        Long firmId,
        UUID mandiId) {
}
