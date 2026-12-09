package com.mandi.api.v1.sales.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

import com.mandi.api.v1.purchase.dto.request.SavePurchaseRequest;
import com.mandi.domain.enums.RateUnit;

/**
 * A sale as typed so far, saved as a draft (PRD 14.2). Decimals as strings, e.g. "4000.000". Only
 * the date is needed for a draft; confirming needs the client, crop, godown, quantity and rate.
 * One-off lines and line choices have the purchase's shape; a sale line is DEDUCT_FROM_INVOICE,
 * FIRM_PAYS (with an expense category) or OTHER_PARTY.
 *
 * @param mandiId      optional: loads that mandi's sale charges
 * @param quantityKg   in kg, up to 3 decimals
 * @param addedRuleIds optional charge rules added to this sale
 * @param oneOffs      fixed-amount lines for this sale only
 * @param lines        removed lines and changed amounts, by rule id or one-off key
 */
public record SaveSaleRequest(LocalDate saleDate, UUID clientId, UUID cropId, UUID godownId, UUID mandiId,
                              BigDecimal quantityKg, BigDecimal rate, RateUnit rateUnit, Integer bagCount,
                              @Size(max = 50) List<UUID> addedRuleIds,
                              @Valid @Size(max = 20) List<SavePurchaseRequest.OneOff> oneOffs,
                              @Valid @Size(max = 100) List<SavePurchaseRequest.LineChoice> lines,
                              @Size(max = 500) String vehicleNo, @Size(max = 500) String clientRef,
                              @Size(max = 2000) String notes) {
}
