package com.mandi.api.v1.crop.dto.request;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * A firm crop (PRD 6).
 *
 * @param nameHi      optional; Hindi bills use the English name when it is empty
 * @param bagWeightKg optional firm default bag weight, e.g. "50" or "37.5"
 */
public record CreateCropRequest(
        @NotBlank @Size(max = 100) String nameEn,
        @Size(max = 100) String nameHi,
        BigDecimal bagWeightKg) {
}
