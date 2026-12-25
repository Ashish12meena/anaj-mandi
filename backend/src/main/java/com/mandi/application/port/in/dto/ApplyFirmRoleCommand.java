package com.mandi.application.port.in.dto;

import java.util.List;
import java.util.UUID;

/** @param memberIds the people the owner was shown and agreed to change; each must still have this role */
public record ApplyFirmRoleCommand(Long actorUserId, Long firmId, UUID roleId, List<UUID> memberIds) {
}
