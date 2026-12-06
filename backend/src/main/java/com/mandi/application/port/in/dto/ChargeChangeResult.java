package com.mandi.application.port.in.dto;

/**
 * One charge in a standard update: the firm's current rule and the standard one.
 */
public record ChargeChangeResult(
        ChargeRuleResult current,
        ChargeRuleResult standard) {
}
