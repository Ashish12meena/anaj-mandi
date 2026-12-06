package com.mandi.api.v1.identity.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The code sent for a first sign-in, and the password the person chooses. */
public record CompleteFirstLoginRequest(
        @NotBlank @Size(max = 20) String mobile,
        @NotBlank @Size(max = 10) String code,
        @NotNull @Size(max = 200) String password) {
}
