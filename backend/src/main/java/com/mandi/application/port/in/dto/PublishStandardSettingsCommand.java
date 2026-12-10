package com.mandi.application.port.in.dto;

import java.util.UUID;

public record PublishStandardSettingsCommand(long adminUserId, UUID mandiId) {
}
