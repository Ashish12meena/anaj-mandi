package com.mandi.api.v1.payment.dto.request;

import jakarta.validation.constraints.Size;

/** Cancelling an approved deduction: the reason is required. */
public record CancelDeductionRequest(@Size(max = 500) String reason) {
}
