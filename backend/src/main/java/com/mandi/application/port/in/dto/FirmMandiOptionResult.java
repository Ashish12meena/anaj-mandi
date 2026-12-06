package com.mandi.application.port.in.dto;

import java.util.UUID;

/** @param id the mandi's public id (a firm has at most one row per mandi) */
public record FirmMandiOptionResult(UUID id, String nameEn, String nameHi, boolean isDefault) {
}
