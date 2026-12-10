package com.mandi.api.v1.admin.dto.request;

import java.math.BigDecimal;
import java.util.UUID;

/** A standard bag weight. {@code cropId}: a system crop, for a new one; a change keeps its crop. */
public record StandardBagWeightRequest(UUID cropId, BigDecimal bagWeightKg) {
}
