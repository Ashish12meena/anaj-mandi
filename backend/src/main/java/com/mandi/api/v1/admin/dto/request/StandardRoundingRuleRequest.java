package com.mandi.api.v1.admin.dto.request;

import java.math.BigDecimal;

import com.mandi.domain.enums.RoundingMethod;
import com.mandi.domain.enums.RoundingTarget;

/** A standard rounding rule (PRD 5.6). {@code target}: for a new rule; a change keeps its target. */
public record StandardRoundingRuleRequest(RoundingTarget target, BigDecimal precision, RoundingMethod mode) {
}
