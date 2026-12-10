package com.mandi.application.port.in.dto;

import java.util.UUID;

/** Rejecting a pending deduction, with an optional note. */
public record RejectDeductionCommand(Long firmId, Long actorUserId, UUID deductionId, String note) {
}
