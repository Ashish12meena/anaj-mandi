package com.mandi.application.port.in.dto;

import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.MovementType;

/**
 * Filters of the stock movement register; null = not applied. {@code page} is 1-based.
 *
 * @param export every row that matches instead of a page (ExportRows); needs the export permission too
 */
public record StockMovementsQuery(Long firmId, Long actorUserId, LocalDate from, LocalDate to, UUID godownId, UUID cropId,
                                  MovementType type, Integer page, Integer size, boolean export) {
}
