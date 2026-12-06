package com.mandi.application.port.in.dto;

/** Settings -> Users of the active firm. */
public record FirmMembersQuery(Long actorUserId, Long firmId) {
}
