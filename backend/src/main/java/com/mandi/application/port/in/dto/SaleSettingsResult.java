package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * What a new sale works with on one date (PRD 14.2-14.4): the mandi's sale charges and the stock
 * of the chosen godown + crop. The charges have the same shape as the purchase ones.
 *
 * @param stock         null until both the godown and the crop are chosen
 * @param awaitingKg    of this crop bought but not received into any godown yet: cannot be sold;
 *                      null without a crop
 */
public record SaleSettingsResult(UUID mandiId, UUID cropId, UUID godownId, LocalDate date,
                                 List<PurchaseSettingsResult.Charge> charges, Stock stock, BigDecimal awaitingKg) {

    /** The godown + crop holding now: what can be sold and what a kg of it cost on average. */
    public record Stock(BigDecimal availableKg, BigDecimal avgCostPerKg, BigDecimal value) {
    }
}
