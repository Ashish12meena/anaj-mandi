package com.mandi.application.port.in.dto;

import java.util.UUID;

public record SetMandiActiveCommand(Long adminUserId, UUID mandiId, boolean active) {
}
