package com.mandi.application.port.in.dto;

import java.time.LocalDate;
import java.util.UUID;

/**
 * The sale charges in force and the stock of a godown + crop.
 *
 * @param mandiId  null = no sale charges (only one-off lines)
 * @param cropId   null = no stock, no crop-specific charges
 * @param godownId null = no stock
 * @param date     null = today
 */
public record SaleSettingsQuery(Long firmId, Long actorUserId, UUID mandiId, UUID cropId, UUID godownId,
                                LocalDate date) {
}
