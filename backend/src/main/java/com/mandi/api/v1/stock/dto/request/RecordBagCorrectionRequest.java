package com.mandi.api.v1.stock.dto.request;

import java.util.UUID;

import com.mandi.domain.enums.BagCorrectionReason;

import jakarta.validation.constraints.Size;

/** Full bags counted now, and the count the screen showed ({@code expectedBags}); always dated today. */
public record RecordBagCorrectionRequest(UUID godownId, UUID cropId, Integer countedBags, Integer expectedBags,
                                         BagCorrectionReason reason, @Size(max = 2000) String notes) {
}
