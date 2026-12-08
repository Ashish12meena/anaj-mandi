package com.mandi.api.v1.admin.dto.request;

import jakarta.validation.constraints.Size;

/** A system crop: both names are required (checked by the use case, so the error names the field). */
public record SystemCropRequest(
        @Size(max = 100) String nameEn,
        @Size(max = 100) String nameHi) {
}
