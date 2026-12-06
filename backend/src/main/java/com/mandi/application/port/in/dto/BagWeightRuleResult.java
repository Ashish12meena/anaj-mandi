package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * The firm + mandi bag weight of a crop (PRD 5.7).
 */
public record BagWeightRuleResult(
        UUID id,
        CropNameResult crop,
        BigDecimal bagWeightKg,
        LocalDate effectiveFrom,
        LocalDate effectiveTo,
        boolean isActive,
        boolean fromStandard) {
}
