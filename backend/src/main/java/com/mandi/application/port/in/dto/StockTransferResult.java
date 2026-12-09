package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.RecordStatus;

/** A stock transfer; {@code value}: what moved, at the source godown's average cost. */
public record StockTransferResult(UUID id, LocalDate transferDate, StockResult.Crop crop, StockResult.Godown fromGodown,
                                  StockResult.Godown toGodown, BigDecimal quantityKg, Integer bagCount,
                                  BigDecimal costPerKg, BigDecimal value, String notes, RecordStatus status,
                                  Instant createdAt, Instant cancelledAt, String cancelReason) {
}
