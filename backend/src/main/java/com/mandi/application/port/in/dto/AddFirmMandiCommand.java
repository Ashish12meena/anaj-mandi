package com.mandi.application.port.in.dto;

import java.util.UUID;

/**
 * Add a supported mandi to the firm, with a copy of its standard settings (PRD 5.1).
 */
public record AddFirmMandiCommand(
        Long actorUserId,
        Long firmId,
        UUID mandiId) {
}
