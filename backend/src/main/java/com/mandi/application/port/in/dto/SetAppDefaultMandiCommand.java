package com.mandi.application.port.in.dto;

import java.util.UUID;

public record SetAppDefaultMandiCommand(Long adminUserId, UUID mandiId) {
}
