package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.WeightDeductionBasis;

/**
 * A weight deduction rule (PRD 5.5).
 *
 * @param crop null = all crops
 */
public record WeightRuleResult(
        UUID id,
        CropNameResult crop,
        WeightDeductionBasis basis,
        BigDecimal value,
        LocalDate effectiveFrom,
        LocalDate effectiveTo,
        boolean isActive,
        boolean fromStandard) {
}
