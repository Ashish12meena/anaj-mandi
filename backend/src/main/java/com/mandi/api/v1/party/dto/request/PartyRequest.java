package com.mandi.api.v1.party.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * A farmer's or client's details (PRD 7.1). Only the name is required. The mobile number may be
 * typed in any common format ("98140 11223", "+91 98140-11223"); a number another record uses is
 * allowed.
 */
public record PartyRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 20) String mobile,
        @Size(max = 254) String email,
        @Size(max = 100) String villageCity,
        @Size(max = 300) String address,
        @Size(max = 100) String district,
        @Size(max = 100) String state,
        @Size(max = 1000) String notes) {
}
