package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.util.UUID;

/** @param bagWeightKg null clears the firm default */
public record SetCropBagWeightCommand(Long actorUserId, Long firmId, UUID cropId, BigDecimal bagWeightKg) {
}
