package com.mandi.api.v1.identity.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.mandi.domain.enums.Language;

/**
 * @param mobile   10-digit Indian mobile, any common format ("98765 43210", "+91 98765-43210")
 * @param password at least 8 characters (checked by the use case: TOO_SHORT)
 * @param language screen language at sign-up; optional, default EN
 */
public record StartRegistrationRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 20) String mobile,
        @Email @Size(max = 254) String email,
        @NotNull @Size(max = 200) String password,
        Language language) {
}
