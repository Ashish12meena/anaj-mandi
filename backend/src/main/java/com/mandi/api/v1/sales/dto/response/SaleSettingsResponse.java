package com.mandi.api.v1.sales.dto.response;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.api.v1.purchase.dto.response.PurchaseSettingsResponse;

/**
 * What a new sale works with: the mandi's sale charges in force on the date (the shape of
 * {@code SaleSettings} in the calculation engines) and the stock of the godown + crop. Decimals are
 * strings.
 *
 * @param stock      null until both a godown and a crop are given
 * @param awaitingKg of the crop bought but not yet received into a godown (cannot be sold); null without a crop
 */
public record SaleSettingsResponse(UUID mandiId, UUID cropId, UUID godownId, LocalDate date,
                                   List<PurchaseSettingsResponse.Charge> charges, Stock stock, String awaitingKg) {

    /** @param value the holding's total value: selling all of it costs all of it */
    public record Stock(String availableKg, String avgCostPerKg, String value) {
    }
}
