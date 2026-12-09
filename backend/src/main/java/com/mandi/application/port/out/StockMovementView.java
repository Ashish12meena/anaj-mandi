package com.mandi.application.port.out;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.mandi.domain.enums.MovementType;
import com.mandi.domain.enums.StockSourceType;

/**
 * One stock movement with the godown + crop balance after it: the sum of that holding's movements
 * up to it, by date and then by the order they were made.
 */
public record StockMovementView(Long id, LocalDate date, MovementType type, Long godownId, Long cropId,
                                BigDecimal quantityKg, Integer bagCount, BigDecimal costPerKg, BigDecimal totalCost,
                                StockSourceType sourceType, Long sourceId, Long reversesMovementId,
                                BigDecimal balanceKg) {
}
