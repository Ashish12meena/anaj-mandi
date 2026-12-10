package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.util.UUID;

import com.mandi.domain.enums.AmountWeightBasis;
import com.mandi.domain.enums.PartBagMode;

/** {@code partBagMinKg}: required with FROM_KG, otherwise ignored. */
public record UpdateStandardMandiSettingsCommand(long adminUserId, UUID mandiId, AmountWeightBasis amountWeightBasis,
                                                 PartBagMode partBagMode, BigDecimal partBagMinKg) {
}
