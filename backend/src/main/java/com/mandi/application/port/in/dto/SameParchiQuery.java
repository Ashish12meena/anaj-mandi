package com.mandi.application.port.in.dto;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Which other purchases carry this Boli Parchi No.
 *
 * @param mandiId  the purchase's mandi: another mandi's numbers do not clash
 * @param date     the purchase date: only its financial year is looked at
 * @param exceptId the purchase being edited, so it does not warn about itself; may be null
 */
public record SameParchiQuery(Long firmId, Long actorUserId, UUID mandiId, String number, LocalDate date, UUID exceptId) {
}
