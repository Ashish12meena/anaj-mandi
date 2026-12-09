package com.mandi.api.v1.expense.dto.request;

import jakarta.validation.constraints.Size;

/** Cancelling an expense: the reason is required. */
public record CancelExpenseRequest(@Size(max = 500) String reason) {
}
