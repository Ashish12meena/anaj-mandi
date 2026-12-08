package com.mandi.api.v1.purchase.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

import com.mandi.domain.enums.ChargeTreatment;
import com.mandi.domain.enums.RateUnit;
import com.mandi.domain.enums.WeightInputMode;

/**
 * A purchase as typed so far, saved as a draft (PRD 9.3). Decimals as strings, e.g. "48.500".
 * Only the date and the mandi are needed for a draft; confirming needs the rest.
 *
 * @param bagWeightKg  typed on this purchase; leave out to use the default bag weight
 * @param addedRuleIds optional charge rules added to this purchase
 * @param oneOffs      fixed-amount lines for this purchase only
 * @param lines        removed lines and changed amounts, by rule id or one-off key
 */
public record SavePurchaseRequest(LocalDate purchaseDate, UUID mandiId, UUID farmerId, UUID cropId, UUID godownId,
                                  WeightInputMode weightMode, Integer bagCount, BigDecimal bagWeightKg,
                                  BigDecimal extraWeightKg, BigDecimal actualWeightKg, BigDecimal rate,
                                  RateUnit rateUnit, Integer vehicleCount, @Size(max = 50) List<UUID> addedRuleIds,
                                  @Valid @Size(max = 20) List<OneOff> oneOffs,
                                  @Valid @Size(max = 100) List<LineChoice> lines,
                                  @Size(max = 500) String variety, BigDecimal moisturePercent,
                                  @Size(max = 500) String qualityNote, @Size(max = 500) String lotRef,
                                  @Size(max = 500) String vehicleNo, @Size(max = 500) String weighmentRef,
                                  @Size(max = 2000) String notes) {

    public record OneOff(@Size(max = 60) String key, @Size(max = 100) String nameEn, @Size(max = 100) String nameHi,
                         BigDecimal amount, ChargeTreatment treatment, UUID expenseCategoryId) {
    }

    public record LineChoice(@Size(max = 60) String ruleId, boolean removed, BigDecimal overrideAmount,
                             @Size(max = 500) String overrideReason) {
    }
}
