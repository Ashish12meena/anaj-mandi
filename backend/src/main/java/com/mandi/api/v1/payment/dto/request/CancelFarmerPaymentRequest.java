package com.mandi.api.v1.payment.dto.request;

import jakarta.validation.constraints.Size;

public record CancelFarmerPaymentRequest(@Size(max = 500) String reason) {
}
