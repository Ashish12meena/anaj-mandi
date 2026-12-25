package com.mandi.api.v1.stock.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.BagCorrectionReason;
import com.mandi.domain.enums.RecordStatus;

/** A corrected bag count: {@code oldCount} was held, {@code newCount} was counted. */
public record BagCorrectionResponse(UUID id, LocalDate correctionDate, StockResponse.Godown godown,
                                    StockResponse.Crop crop, int oldCount, int newCount, BagCorrectionReason reason,
                                    String notes, RecordStatus status, Instant createdAt, Instant cancelledAt,
                                    String cancelReason) {
}
