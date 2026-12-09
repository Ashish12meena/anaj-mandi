package com.mandi.api.v1.stock.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.Size;

import com.mandi.domain.enums.AdjustmentReason;

/** A stock correction (PRD 11.5). {@code quantityKg} signed: "120.000" adds, "-120.000" takes off. */
public record RecordStockAdjustmentRequest(LocalDate adjustmentDate, UUID godownId, UUID cropId, BigDecimal quantityKg,
                                           AdjustmentReason reason, @Size(max = 2000) String notes) {
}
