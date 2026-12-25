package com.mandi.application.port.in.dto;

import java.util.Set;
import java.util.UUID;

import com.mandi.domain.enums.Permission;

/**
 * A saved set of ticks.
 *
 * @param starterKey one of the four roles every firm starts with, kept after a rename; null for a role the owner added
 * @param users      members with this role whose access is not deactivated
 */
public record FirmRoleResult(UUID id, String name, String starterKey, Set<Permission> permissions, long users) {
}
