package com.mandi.api.v1.payment.dto.request;

import jakarta.validation.constraints.Size;

public record CancelClientReceiptRequest(@Size(max = 500) String reason) {
}
