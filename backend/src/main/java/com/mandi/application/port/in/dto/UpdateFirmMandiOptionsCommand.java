package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.util.UUID;

import com.mandi.domain.enums.AmountWeightBasis;
import com.mandi.domain.enums.PartBagMode;

/**
 * Weight used for the amount and the part-filled bag rule (PRD 5.3, 9.4).
 *
 * @param partBagMinKg required when partBagMode is FROM_KG, otherwise ignored
 */
public record UpdateFirmMandiOptionsCommand(
        Long actorUserId,
        Long firmId,
        UUID mandiId,
        AmountWeightBasis amountWeightBasis,
        PartBagMode partBagMode,
        BigDecimal partBagMinKg) {
}
