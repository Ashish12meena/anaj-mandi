package com.mandi.application.port.in.dto;

import java.util.UUID;

public record AdminMandiQuery(Long adminUserId, UUID mandiId) {
}
