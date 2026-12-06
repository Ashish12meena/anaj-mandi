package com.mandi.api.v1.mandi.dto.request;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

/** @param mandiId a supported mandi's public id (GET /api/v1/firm-mandis lists the ones still available) */
public record AddFirmMandiRequest(@NotNull UUID mandiId) {
}
