package com.mandi.api.v1.mandi.dto.request;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotNull;

import com.mandi.domain.enums.AmountWeightBasis;
import com.mandi.domain.enums.PartBagMode;

/**
 * Firm-level options of a mandi (PRD 5.3, 9.4).
 *
 * @param partBagMinKg required when partBagMode is FROM_KG (e.g. "10"), otherwise ignored
 */
public record FirmMandiOptionsRequest(
        @NotNull AmountWeightBasis amountWeightBasis,
        @NotNull PartBagMode partBagMode,
        BigDecimal partBagMinKg) {
}
