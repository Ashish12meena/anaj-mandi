package com.mandi.api.v1.identity.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The new number and the code sent to it. */
public record ConfirmMobileChangeRequest(
        @NotBlank @Size(max = 20) String newMobile,
        @NotBlank @Size(max = 10) String code) {
}
