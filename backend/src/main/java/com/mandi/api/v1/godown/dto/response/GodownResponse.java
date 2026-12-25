package com.mandi.api.v1.godown.dto.response;

import java.util.List;
import java.util.UUID;

/**
 * A godown and the stock it holds. Quantities and money are decimal strings (docs/architecture.md:
 * decimals travel as strings).
 *
 * @param stockValue total value of the stock, at weighted average cost; null (and no stock lines) for a
 *                   member who may not see stock
 */
public record GodownResponse(UUID id, String name, String address, boolean isDefault, boolean isActive,
                             List<Stock> stock, String stockValue) {

    /** @param quantityKg e.g. "4000.000" */
    public record Stock(UUID cropId, String cropNameEn, String cropNameHi, String quantityKg, int bagCount, String value) {
    }
}
