package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.RoundingMethod;
import com.mandi.domain.enums.RoundingTarget;

/**
 * Add a rounding rule (ruleId null) or change one from a date (PRD 5.6).
 */
public record SaveRoundingRuleCommand(
        Long actorUserId,
        Long firmId,
        UUID mandiId,
        UUID ruleId,
        RoundingTarget target,
        BigDecimal precision,
        RoundingMethod mode,
        LocalDate effectiveFrom) {
}
