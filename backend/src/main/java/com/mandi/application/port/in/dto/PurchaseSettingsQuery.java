package com.mandi.application.port.in.dto;

import java.time.LocalDate;
import java.util.UUID;

/**
 * The rules in force for a purchase in this mandi on this date.
 *
 * @param cropId null = rules for all crops only (no crop chosen yet)
 * @param date   null = today
 */
public record PurchaseSettingsQuery(Long firmId, Long actorUserId, UUID mandiId, UUID cropId, LocalDate date) {
}
