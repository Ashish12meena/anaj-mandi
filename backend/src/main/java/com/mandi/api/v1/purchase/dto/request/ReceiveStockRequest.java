package com.mandi.api.v1.purchase.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.Size;

/**
 * Grain of a confirmed purchase arriving in a godown (PRD 11.2). Weight as a string, e.g. "2450.500";
 * at most what is still to be received.
 */
public record ReceiveStockRequest(LocalDate receiptDate, UUID godownId, BigDecimal quantityKg, Integer bagCount,
                                  @Size(max = 2000) String notes) {
}
