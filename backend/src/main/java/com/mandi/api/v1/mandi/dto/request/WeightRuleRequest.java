package com.mandi.api.v1.mandi.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;

import com.mandi.domain.enums.WeightDeductionBasis;

/**
 * A weight deduction (PRD 5.5), new or replacing one from {@code effectiveFrom}.
 *
 * @param cropId null = all crops
 * @param value  kg per bag, kg per quintal, or a percentage of gross weight (at most 100)
 */
public record WeightRuleRequest(
        UUID cropId,
        @NotNull WeightDeductionBasis basis,
        @NotNull BigDecimal value,
        @NotNull LocalDate effectiveFrom) {
}
