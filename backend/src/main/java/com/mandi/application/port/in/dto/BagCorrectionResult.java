package com.mandi.application.port.in.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.BagCorrectionReason;
import com.mandi.domain.enums.RecordStatus;

/** A corrected bag count: {@code oldCount} was held, {@code newCount} was counted. */
public record BagCorrectionResult(UUID id, LocalDate correctionDate, StockResult.Godown godown, StockResult.Crop crop,
                                  int oldCount, int newCount, BagCorrectionReason reason, String notes,
                                  RecordStatus status, Instant createdAt, Instant cancelledAt, String cancelReason) {
}
