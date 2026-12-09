package com.mandi.api.v1.stock.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.Size;

/** Grain moved between two godowns (PRD 11.4). Weight in kg, e.g. "2500.500". */
public record RecordStockTransferRequest(LocalDate transferDate, UUID cropId, UUID fromGodownId, UUID toGodownId,
                                         BigDecimal quantityKg, Integer bagCount, @Size(max = 2000) String notes) {
}
