package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Set the firm + mandi bag weight of a crop from a date; null ends it (PRD 5.7).
 */
public record SetMandiBagWeightCommand(
        Long actorUserId,
        Long firmId,
        UUID mandiId,
        UUID cropId,
        BigDecimal bagWeightKg,
        LocalDate effectiveFrom) {
}
