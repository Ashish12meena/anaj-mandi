package com.mandi.application.port.out;

import java.time.LocalDate;

import com.mandi.domain.enums.MovementType;

/**
 * Filters of the stock movement register (PRD 11.6, 19.3); a null filter is not applied.
 *
 * @param page 0-based
 */
public record StockMovementCriteria(LocalDate from, LocalDate to, Long godownId, Long cropId, MovementType type,
                                    int page, int size) {
}
