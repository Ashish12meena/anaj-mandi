package com.mandi.api.v1.role.dto.request;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotEmpty;

/** @param memberIds the people the owner was shown and agreed to change */
public record ApplyFirmRoleRequest(@NotEmpty List<UUID> memberIds) {
}
