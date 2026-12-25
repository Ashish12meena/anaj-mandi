package com.mandi.application.port.in.dto;

import java.util.UUID;

import com.mandi.domain.enums.BagCorrectionReason;

/** {@code countedBags}: full bags counted now; {@code expectedBags}: the count the user was shown. */
public record RecordBagCorrectionCommand(Long firmId, Long actorUserId, UUID godownId, UUID cropId, Integer countedBags,
                                         Integer expectedBags, BagCorrectionReason reason, String notes) {
}
