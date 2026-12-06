package com.mandi.api.v1.crop.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** New names of one of the firm's own crops. */
public record UpdateCropRequest(
        @NotBlank @Size(max = 100) String nameEn,
        @Size(max = 100) String nameHi) {
}
