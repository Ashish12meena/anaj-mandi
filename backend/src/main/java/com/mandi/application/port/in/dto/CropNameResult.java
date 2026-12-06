package com.mandi.application.port.in.dto;

import java.util.UUID;

/**
 * A crop a rule points at.
 */
public record CropNameResult(
        UUID id,
        String nameEn,
        String nameHi) {
}
