package com.mandi.api.v1.stock.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.AdjustmentReason;
import com.mandi.domain.enums.RecordStatus;

/** A stock adjustment; {@code quantityKg} and {@code value} signed (+ a gain, - a loss). */
public record StockAdjustmentResponse(UUID id, LocalDate adjustmentDate, StockResponse.Godown godown,
                                      StockResponse.Crop crop, String quantityKg, String costPerKg, String value,
                                      AdjustmentReason reason, String notes, RecordStatus status, Instant createdAt,
                                      Instant cancelledAt, String cancelReason) {
}
