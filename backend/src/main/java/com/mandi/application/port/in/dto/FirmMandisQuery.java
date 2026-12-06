package com.mandi.application.port.in.dto;

/**
 * The mandis of the active firm (PRD 5.1-5.3).
 */
public record FirmMandisQuery(
        Long actorUserId,
        Long firmId) {
}
