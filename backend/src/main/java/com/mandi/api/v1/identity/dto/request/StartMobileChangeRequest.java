package com.mandi.api.v1.identity.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The new sign-in number and the user's password; a code goes to the new number. */
public record StartMobileChangeRequest(
        @NotBlank @Size(max = 20) String newMobile,
        @NotBlank @Size(max = 200) String password) {
}
