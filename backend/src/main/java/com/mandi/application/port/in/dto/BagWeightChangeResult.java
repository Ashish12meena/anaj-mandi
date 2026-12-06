package com.mandi.application.port.in.dto;

/**
 * One bag weight in a standard update.
 */
public record BagWeightChangeResult(
        BagWeightRuleResult current,
        BagWeightRuleResult standard) {
}
