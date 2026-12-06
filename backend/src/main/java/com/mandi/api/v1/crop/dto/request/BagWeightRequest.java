package com.mandi.api.v1.crop.dto.request;

import java.math.BigDecimal;

/** @param bagWeightKg the firm default bag weight; null clears it */
public record BagWeightRequest(BigDecimal bagWeightKg) {
}
