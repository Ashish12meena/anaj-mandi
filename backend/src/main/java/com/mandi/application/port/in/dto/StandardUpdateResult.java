package com.mandi.application.port.in.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * What applying the standard update would change (PRD 5.1, Data Model 12.6). Each change
 * pairs the firm's current rule with the new standard one; either side may be null (a new
 * standard rule, or one the platform removed). Rules already equal to the standard are left out.
 */
public record StandardUpdateResult(
        UUID mandiId,
        int version,
        int appliedVersion,
        Instant publishedAt,
        List<ChargeChangeResult> charges,
        List<WeightRuleChangeResult> weightRules,
        List<RoundingRuleChangeResult> roundingRules,
        List<BagWeightChangeResult> bagWeights) {
}
