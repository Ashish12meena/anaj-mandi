package com.mandi.application.port.in.dto;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Apply the standard update from a date after the lock date (Data Model 5.8).
 */
public record ApplyStandardUpdateCommand(
        Long actorUserId,
        Long firmId,
        UUID mandiId,
        LocalDate effectiveFrom) {
}
