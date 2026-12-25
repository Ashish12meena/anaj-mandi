package com.mandi.api.v1.role.dto.response;

import java.util.List;
import java.util.UUID;

/**
 * @param starterKey staff, buying_agent, accountant or godown_keeper for the roles every firm starts with; else null
 * @param users      members with this role whose access is not deactivated
 */
public record FirmRoleResponse(UUID id, String name, String starterKey, List<String> permissions, long users) {
}
