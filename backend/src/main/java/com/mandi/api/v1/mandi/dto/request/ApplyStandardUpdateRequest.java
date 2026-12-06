package com.mandi.api.v1.mandi.dto.request;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;

/** @param effectiveFrom the day the standard rules start; after the lock date */
public record ApplyStandardUpdateRequest(@NotNull LocalDate effectiveFrom) {
}
