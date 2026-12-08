package com.mandi.api.v1.admin.dto.request;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

public record AppDefaultMandiRequest(@NotNull UUID mandiId) {
}
