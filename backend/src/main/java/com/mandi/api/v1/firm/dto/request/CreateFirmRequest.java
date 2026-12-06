package com.mandi.api.v1.firm.dto.request;

import java.util.UUID;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Firm registration (PRD 4.2). Only name and mobile are required.
 *
 * @param mandiId a supported mandi's id; leave out to use the app default mandi
 */
public record CreateFirmRequest(
        @NotBlank @Size(max = 150) String name,
        @Size(max = 100) String ownerName,
        @NotBlank @Size(max = 20) String mobile,
        @Email @Size(max = 254) String email,
        @Size(max = 300) String address,
        @Size(max = 100) String city,
        @Size(max = 100) String district,
        @Size(max = 100) String state,
        @Pattern(regexp = "^[1-9][0-9]{5}$") String pincode,
        @Size(max = 300) String businessInfo,
        UUID mandiId) {
}
