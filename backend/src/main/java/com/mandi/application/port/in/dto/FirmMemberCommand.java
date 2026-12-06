package com.mandi.application.port.in.dto;

import java.util.UUID;

/** An action on one member that needs nothing else (deactivate, reactivate). */
public record FirmMemberCommand(Long actorUserId, Long firmId, UUID memberId) {
}
