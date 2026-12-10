package com.mandi.api.v1.admin.dto.request;

import java.math.BigDecimal;
import java.util.UUID;

import com.mandi.domain.enums.WeightDeductionBasis;

/** A standard weight deduction rule (PRD 5.5). {@code cropId}: a system crop; null = all crops. */
public record StandardWeightRuleRequest(UUID cropId, WeightDeductionBasis basis, BigDecimal value) {
}
