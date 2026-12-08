package com.mandi.api.v1.purchase.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * The offline calculator's settings for the active firm (PRD 9.10): its mandis and crops, and for
 * each mandi and crop the rules in force on {@code date}, in the shape of {@link PurchaseSettingsResponse}.
 * Kept on the device until the next download or log out.
 */
public record PurchaseSettingsBundleResponse(UUID firmId, String firmName, Instant settingsChangedAt, LocalDate date,
                                             List<Mandi> mandis, List<Crop> crops, List<PurchaseSettingsResponse> settings) {

    public record Mandi(UUID id, String nameEn, String nameHi, boolean isDefault) {
    }

    public record Crop(UUID id, String nameEn, String nameHi) {
    }
}
