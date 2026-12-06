package com.mandi.api.v1.mandi.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * What applying the mandi's standard update changes (PRD 5.1). Each change pairs the firm's
 * current rule with the standard one; {@code current} is null for a rule the firm does not have
 * yet, {@code standard} null for one the platform removed. The standard side has no id or dates.
 */
public record StandardUpdateResponse(UUID mandiId, int version, int appliedVersion, Instant publishedAt,
                                     List<Change<MandiRulesResponse.Charge>> charges,
                                     List<Change<MandiRulesResponse.WeightRule>> weightRules,
                                     List<Change<MandiRulesResponse.Rounding>> roundingRules,
                                     List<Change<MandiRulesResponse.BagWeight>> bagWeights) {

    public record Change<T>(T current, T standard) {
    }
}
