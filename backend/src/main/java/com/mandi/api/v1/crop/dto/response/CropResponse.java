package com.mandi.api.v1.crop.dto.response;

import java.util.UUID;

/**
 * @param isSystem    a platform crop: names fixed, cannot be deactivated by the firm
 * @param bagWeightKg the firm default bag weight as a decimal string, null when none is set
 */
public record CropResponse(UUID id, String nameEn, String nameHi, boolean isSystem, boolean isActive, String bagWeightKg) {
}
