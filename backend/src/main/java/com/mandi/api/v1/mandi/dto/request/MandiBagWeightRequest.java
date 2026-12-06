package com.mandi.api.v1.mandi.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;

/** @param bagWeightKg the firm + mandi bag weight from {@code effectiveFrom}; null = none from that date */
public record MandiBagWeightRequest(BigDecimal bagWeightKg, @NotNull LocalDate effectiveFrom) {
}
