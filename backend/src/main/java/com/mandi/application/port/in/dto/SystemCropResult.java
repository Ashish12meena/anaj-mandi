package com.mandi.application.port.in.dto;

import java.util.UUID;

public record SystemCropResult(UUID id, String nameEn, String nameHi, boolean isActive) {
}
