package com.mandi.api.v1.member.dto.request;

import jakarta.validation.constraints.NotNull;

import com.mandi.domain.enums.MembershipRole;

public record MemberRoleRequest(@NotNull MembershipRole role) {
}
