package com.mandi.api.v1.godown.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A new godown, or the new name and address of one. */
public record GodownRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 300) String address) {
}
