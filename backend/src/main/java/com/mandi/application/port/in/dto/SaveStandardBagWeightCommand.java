package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.util.UUID;

/** {@code ruleId} null = a new bag weight, for a system crop with none yet; a change keeps its crop. */
public record SaveStandardBagWeightCommand(long adminUserId, UUID mandiId, UUID ruleId, UUID cropId, BigDecimal bagWeightKg) {
}
