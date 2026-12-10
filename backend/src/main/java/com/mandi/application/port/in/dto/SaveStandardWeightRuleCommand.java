package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.util.UUID;

import com.mandi.domain.enums.WeightDeductionBasis;

/** {@code ruleId} null = a new rule. {@code cropId}: a system crop; null = all crops. */
public record SaveStandardWeightRuleCommand(long adminUserId, UUID mandiId, UUID ruleId, UUID cropId, WeightDeductionBasis basis,
                                            BigDecimal value) {
}
