package com.mandi.application.port.in.dto;

import java.math.BigDecimal;

/** @param bagWeightKg optional firm default bag weight */
public record CreateCropCommand(Long actorUserId, Long firmId, String nameEn, String nameHi, BigDecimal bagWeightKg) {
}
