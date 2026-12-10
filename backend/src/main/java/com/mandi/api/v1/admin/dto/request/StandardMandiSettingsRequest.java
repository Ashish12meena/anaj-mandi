package com.mandi.api.v1.admin.dto.request;

import java.math.BigDecimal;

import com.mandi.domain.enums.AmountWeightBasis;
import com.mandi.domain.enums.PartBagMode;

/** The weight amounts are worked out on and the part-filled bag rule; {@code partBagMinKg} only with FROM_KG. */
public record StandardMandiSettingsRequest(AmountWeightBasis amountWeightBasis, PartBagMode partBagMode, BigDecimal partBagMinKg) {
}
