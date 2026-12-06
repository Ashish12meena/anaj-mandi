package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * @param isSystem    a platform crop: names fixed, always active for firms
 * @param bagWeightKg the firm's default bag weight, null when none is set
 */
public record CropResult(UUID id, String nameEn, String nameHi, boolean isSystem, boolean isActive,
                         BigDecimal bagWeightKg) {
}
