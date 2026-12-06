package com.mandi.api.v1.member.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import com.mandi.domain.enums.MembershipRole;

/** A person to add by name and mobile number; role defaults to staff. */
public record AddFirmMemberRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 20) String mobile,
        MembershipRole role) {
}
