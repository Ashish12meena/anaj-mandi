package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.RateUnit;

/**
 * A sale as typed so far (PRD 14.2), saved as a draft. Everything but the date may still be
 * missing; confirming checks that nothing required is. One-off lines and line choices have the
 * purchase's shape; a sale's treatments are DEDUCT_FROM_INVOICE, FIRM_PAYS and OTHER_PARTY.
 *
 * @param saleId       null when creating
 * @param mandiId      optional: only to load that mandi's sale charges
 * @param quantityKg   always in kg (the screen converts quintals)
 * @param addedRuleIds optional charge rules the user added (rule ids)
 * @param oneOffs      lines typed for this sale only (PRD 14.3)
 * @param lines        removals and overrides, by rule id or one-off key
 */
public record SaveSaleCommand(Long firmId, Long actorUserId, UUID saleId, LocalDate saleDate, UUID clientId, UUID cropId,
                             UUID godownId, UUID mandiId, BigDecimal quantityKg, BigDecimal rate, RateUnit rateUnit,
                             Integer bagCount, List<UUID> addedRuleIds, List<SavePurchaseCommand.OneOff> oneOffs,
                             List<SavePurchaseCommand.LineChoice> lines, String vehicleNo, String clientRef,
                             String notes) {
}
