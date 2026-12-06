package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.AmountWeightBasis;
import com.mandi.domain.enums.PartBagMode;

/**
 * One mandi the firm works in, with its firm-level options (PRD 5.2, 5.3).
 *
 * @param id                      the mandi's public id (firm_mandis has none of its own)
 * @param addedOn                 the business date the firm added it
 * @param standardUpdateAvailable the platform published standard settings the firm has not applied yet
 * @param mandiActive             false when the administrator has deactivated the mandi (the firm keeps using it)
 */
public record FirmMandiResult(
        UUID id,
        String nameEn,
        String nameHi,
        String city,
        String district,
        String state,
        boolean isDefault,
        LocalDate addedOn,
        AmountWeightBasis amountWeightBasis,
        PartBagMode partBagMode,
        BigDecimal partBagMinKg,
        boolean standardUpdateAvailable,
        Instant standardPublishedAt,
        boolean mandiActive) {
}
