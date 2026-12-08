package com.mandi.api.v1.purchase.dto.request;

import jakarta.validation.constraints.Size;

public record CancelPurchaseRequest(@Size(max = 500) String reason) {
}
