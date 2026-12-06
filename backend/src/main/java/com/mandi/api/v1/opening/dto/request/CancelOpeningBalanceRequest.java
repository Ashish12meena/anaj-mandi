package com.mandi.api.v1.opening.dto.request;

import jakarta.validation.constraints.Size;

/** @param reason required */
public record CancelOpeningBalanceRequest(@Size(max = 500) String reason) {
}
