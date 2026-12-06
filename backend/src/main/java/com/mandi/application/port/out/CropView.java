package com.mandi.application.port.out;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * A crop as one firm sees it: a system crop (firmId null) or the firm's own, with the firm's
 * default bag weight for it (null = none set).
 */
public record CropView(Long cropId, UUID publicId, Long firmId, String nameEn, String nameHi, boolean isActive,
                       BigDecimal bagWeightKg) {

    public boolean isSystem() {
        return firmId == null;
    }
}
