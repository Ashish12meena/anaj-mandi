package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * A request for an additional deduction from a farmer (PRD 12.4).
 *
 * @param purchaseId optional: the farmer's confirmed purchase it settles part of
 */
public record RequestDeductionCommand(Long firmId, Long actorUserId, UUID farmerId, LocalDate requestDate, BigDecimal amount,
                                      String reason, UUID purchaseId) {
}
