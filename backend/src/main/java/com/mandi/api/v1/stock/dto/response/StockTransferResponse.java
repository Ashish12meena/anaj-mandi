package com.mandi.api.v1.stock.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.RecordStatus;

/** A stock transfer; {@code value}: what moved, at the source godown's average cost. */
public record StockTransferResponse(UUID id, LocalDate transferDate, StockResponse.Crop crop,
                                    StockResponse.Godown fromGodown, StockResponse.Godown toGodown, String quantityKg,
                                    Integer bagCount, String costPerKg, String value, String notes, RecordStatus status,
                                    Instant createdAt, Instant cancelledAt, String cancelReason) {
}
