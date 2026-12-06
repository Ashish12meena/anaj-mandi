package com.mandi.api.v1.period.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** @param financialYear e.g. "2026-27" */
public record CloseYearRequest(@NotBlank @Pattern(regexp = "^[0-9]{4}-[0-9]{2}$") String financialYear) {
}
