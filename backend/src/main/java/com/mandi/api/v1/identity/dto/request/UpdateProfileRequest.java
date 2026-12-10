package com.mandi.api.v1.identity.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** My account: name and contact details; blank optional fields are cleared. */
public record UpdateProfileRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 200) String email,
        @Size(max = 20) String alternateMobile,
        @Size(max = 100) String city,
        @Size(max = 100) String state,
        @Size(max = 500) String address) {
}
