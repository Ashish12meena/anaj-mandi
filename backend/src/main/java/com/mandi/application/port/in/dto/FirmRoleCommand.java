package com.mandi.application.port.in.dto;

import java.util.UUID;

/** An action on one role that needs nothing else (delete). */
public record FirmRoleCommand(Long actorUserId, Long firmId, UUID roleId) {
}
