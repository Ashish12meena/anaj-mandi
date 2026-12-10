package com.mandi.application.port.in.dto;

import java.util.UUID;

/** Cancelling an approved deduction: the reason is required. */
public record CancelDeductionCommand(Long firmId, Long actorUserId, UUID deductionId, String reason) {
}
