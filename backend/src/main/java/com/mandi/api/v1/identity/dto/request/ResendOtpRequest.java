package com.mandi.api.v1.identity.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.mandi.domain.enums.OtpPurpose;

/** @param purpose REGISTER or RESET_PASSWORD */
public record ResendOtpRequest(
        @NotBlank @Size(max = 20) String mobile,
        @NotNull OtpPurpose purpose) {
}
