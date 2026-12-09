package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.AdjustmentReason;
import com.mandi.domain.enums.RecordStatus;

/** A stock adjustment; {@code quantityKg} and {@code value} are signed (+ a gain, - a loss). */
public record StockAdjustmentResult(UUID id, LocalDate adjustmentDate, StockResult.Godown godown, StockResult.Crop crop,
                                    BigDecimal quantityKg, BigDecimal costPerKg, BigDecimal value,
                                    AdjustmentReason reason, String notes, RecordStatus status, Instant createdAt,
                                    Instant cancelledAt, String cancelReason) {
}
