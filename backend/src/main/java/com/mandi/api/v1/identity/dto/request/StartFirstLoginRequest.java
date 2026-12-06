package com.mandi.api.v1.identity.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StartFirstLoginRequest(@NotBlank @Size(max = 20) String mobile) {
}
