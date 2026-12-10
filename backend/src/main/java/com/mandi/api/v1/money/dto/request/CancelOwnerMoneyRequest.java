package com.mandi.api.v1.money.dto.request;

import jakarta.validation.constraints.Size;

public record CancelOwnerMoneyRequest(@Size(max = 500) String reason) {
}
