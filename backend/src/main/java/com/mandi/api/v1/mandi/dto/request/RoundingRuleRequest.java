package com.mandi.api.v1.mandi.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;

import com.mandi.domain.enums.RoundingMethod;
import com.mandi.domain.enums.RoundingTarget;

/**
 * A rounding rule (PRD 5.6), new or replacing one from {@code effectiveFrom}.
 *
 * @param target    required for a new rule; a change keeps the old rule's (one rule per target)
 * @param precision e.g. "1", "0.5", "0.01"
 */
public record RoundingRuleRequest(
        RoundingTarget target,
        @NotNull BigDecimal precision,
        @NotNull RoundingMethod mode,
        @NotNull LocalDate effectiveFrom) {
}
