package com.mandi.api.v1.member.dto.request;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * @param firmRoleId  the role the ticks started from; null = "No role"
 * @param permissions every ticked permission, e.g. {@code purchase.cancel}
 */
public record MemberPermissionsRequest(UUID firmRoleId, @NotNull @Size(max = 200) List<String> permissions) {
}
