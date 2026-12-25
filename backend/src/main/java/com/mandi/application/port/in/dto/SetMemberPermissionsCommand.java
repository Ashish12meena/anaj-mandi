package com.mandi.application.port.in.dto;

import java.util.List;
import java.util.UUID;

/**
 * @param firmRoleId  the role the ticks started from; null = "No role"
 * @param permissions every ticked permission ({@code purchase.cancel}); replaces the member's ticks
 */
public record SetMemberPermissionsCommand(Long actorUserId, Long firmId, UUID memberId, UUID firmRoleId,
                                          List<String> permissions) {
}
