package com.mandi.api.v1.identity.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The mobile the code was sent to and the 6-digit code from the SMS. */
public record VerifyOtpRequest(
        @NotBlank @Size(max = 20) String mobile,
        @NotBlank @Size(max = 10) String code) {
}
