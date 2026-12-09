package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.AdjustmentReason;

/** {@code quantityKg}: signed, + adds stock, - takes it away. */
public record RecordStockAdjustmentCommand(Long firmId, Long actorUserId, LocalDate adjustmentDate, UUID godownId,
                                           UUID cropId, BigDecimal quantityKg, AdjustmentReason reason, String notes) {
}
