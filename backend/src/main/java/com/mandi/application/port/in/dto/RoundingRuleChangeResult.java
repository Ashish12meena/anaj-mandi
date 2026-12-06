package com.mandi.application.port.in.dto;

/**
 * One rounding rule in a standard update.
 */
public record RoundingRuleChangeResult(
        RoundingRuleResult current,
        RoundingRuleResult standard) {
}
