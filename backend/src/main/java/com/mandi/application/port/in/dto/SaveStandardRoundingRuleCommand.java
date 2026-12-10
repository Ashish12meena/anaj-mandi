package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.util.UUID;

import com.mandi.domain.enums.RoundingMethod;
import com.mandi.domain.enums.RoundingTarget;

/** {@code ruleId} null = a new rule, which needs a {@code target} with no rule yet; a change keeps its target. */
public record SaveStandardRoundingRuleCommand(long adminUserId, UUID mandiId, UUID ruleId, RoundingTarget target,
                                              BigDecimal precision, RoundingMethod mode) {
}
