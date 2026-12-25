package com.mandi.application.port.in.dto;

import java.util.List;
import java.util.UUID;

/**
 * @param roleId      null when adding
 * @param permissions every ticked permission; replaces the role's ticks, never those of its users
 */
public record SaveFirmRoleCommand(Long actorUserId, Long firmId, UUID roleId, String name, List<String> permissions) {
}
