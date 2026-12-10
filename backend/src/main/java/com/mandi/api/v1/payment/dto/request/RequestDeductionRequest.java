package com.mandi.api.v1.payment.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.Size;

/**
 * A request for an additional deduction from a farmer (PRD 12.4). The amount as a string, e.g. "250.00".
 *
 * @param purchaseId optional: the farmer's confirmed purchase it settles part of
 */
public record RequestDeductionRequest(UUID farmerId, LocalDate requestDate, BigDecimal amount, @Size(max = 500) String reason,
                                      UUID purchaseId) {
}
