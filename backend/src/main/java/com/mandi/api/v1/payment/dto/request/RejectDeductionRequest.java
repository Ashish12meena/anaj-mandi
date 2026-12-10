package com.mandi.api.v1.payment.dto.request;

import jakarta.validation.constraints.Size;

/** Rejecting a pending deduction, with an optional note. */
public record RejectDeductionRequest(@Size(max = 500) String note) {
}
