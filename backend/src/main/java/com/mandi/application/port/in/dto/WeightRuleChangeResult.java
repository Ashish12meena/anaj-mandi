package com.mandi.application.port.in.dto;

/**
 * One weight deduction in a standard update.
 */
public record WeightRuleChangeResult(
        WeightRuleResult current,
        WeightRuleResult standard) {
}
