package com.mandi.application.port.in.dto;

import java.util.UUID;

public record CancelExpenseCommand(Long firmId, Long actorUserId, UUID expenseId, String reason) {
}
