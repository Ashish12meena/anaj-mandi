package com.mandi.application.port.in.dto;

import java.util.UUID;

/** @param firmId public id of the firm to open */
public record SwitchFirmCommand(Long actorUserId, UUID firmId) {
}
