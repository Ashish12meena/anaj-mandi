package com.mandi.application.port.in.dto;

/** @param firmId the active firm (internal id, from the session) */
public record FirmSettingsQuery(Long actorUserId, Long firmId) {
}
