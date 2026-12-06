package com.mandi.application.port.in.dto;

import java.util.UUID;

public record GodownOptionResult(UUID id, String name, boolean isDefault) {
}
