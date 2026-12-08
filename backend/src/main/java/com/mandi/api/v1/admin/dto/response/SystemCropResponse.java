package com.mandi.api.v1.admin.dto.response;

import java.util.UUID;

public record SystemCropResponse(UUID id, String nameEn, String nameHi, boolean isActive) {
}
