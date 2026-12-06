package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.WeightDeductionBasis;

/**
 * Add a weight deduction (ruleId null) or change one from a date (PRD 5.5).
 */
public record SaveWeightRuleCommand(
        Long actorUserId,
        Long firmId,
        UUID mandiId,
        UUID ruleId,
        UUID cropId,
        WeightDeductionBasis basis,
        BigDecimal value,
        LocalDate effectiveFrom) {
}
