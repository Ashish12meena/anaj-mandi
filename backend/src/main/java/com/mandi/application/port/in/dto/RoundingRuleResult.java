package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.RoundingMethod;
import com.mandi.domain.enums.RoundingTarget;

/**
 * A rounding rule (PRD 5.6).
 */
public record RoundingRuleResult(
        UUID id,
        RoundingTarget target,
        BigDecimal precision,
        RoundingMethod mode,
        LocalDate effectiveFrom,
        LocalDate effectiveTo,
        boolean isActive,
        boolean fromStandard) {
}
