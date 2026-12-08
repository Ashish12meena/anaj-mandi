package com.mandi.application.port.in.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * The settings bundle for the offline calculator (Data Model 11.3): the firm's active mandis and
 * crops, and the rules in force on {@code date} for every mandi and crop, worked out by the same
 * code as the purchase screen. No party, transaction or money data.
 *
 * @param settingsChangedAt when the firm last changed a calculation setting
 */
public record PurchaseSettingsBundleResult(UUID firmId, String firmName, Instant settingsChangedAt, LocalDate date,
                                           List<Mandi> mandis, List<Crop> crops, List<PurchaseSettingsResult> settings) {

    public record Mandi(UUID id, String nameEn, String nameHi, boolean isDefault) {
    }

    public record Crop(UUID id, String nameEn, String nameHi) {
    }
}
