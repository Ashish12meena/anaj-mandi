package com.mandi.api.v1.mandi.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.AmountWeightBasis;
import com.mandi.domain.enums.PartBagMode;

/**
 * A mandi the firm works in (PRD 5.2, 5.3).
 *
 * @param id                      the mandi's public id: the URLs below /api/v1/firm-mandis use it
 * @param partBagMinKg            decimal string, set only when partBagMode is FROM_KG
 * @param standardUpdateAvailable "Updated standard charges available" (PRD 5.1)
 * @param standardPublishedAt     when that update was published; null when there is none
 * @param mandiActive             false when the administrator deactivated the mandi; the firm keeps using it
 */
public record FirmMandiResponse(UUID id, String nameEn, String nameHi, String city, String district, String state,
                                boolean isDefault, LocalDate addedOn, AmountWeightBasis amountWeightBasis,
                                PartBagMode partBagMode, String partBagMinKg, boolean standardUpdateAvailable,
                                Instant standardPublishedAt, boolean mandiActive) {
}
