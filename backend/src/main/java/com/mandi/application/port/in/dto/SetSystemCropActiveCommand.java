package com.mandi.application.port.in.dto;

import java.util.UUID;

public record SetSystemCropActiveCommand(Long adminUserId, UUID cropId, boolean active) {
}
