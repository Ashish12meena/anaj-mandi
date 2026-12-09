package com.mandi.domain.calculation;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

import com.mandi.domain.enums.RateUnit;

/**
 * What was typed on a sale, with the user's charge choices and the stock of the chosen godown +
 * crop. The same shape as {@code SaleInput} in the TypeScript engine.
 *
 * @param stock        the godown + crop holding when the sale is worked out; null until both are chosen
 * @param addedRuleIds optional charge rules the user added
 * @param lines        removals and overrides, by rule id or one-off key
 */
public record SaleInput(BigDecimal quantityKg, BigDecimal rate, RateUnit rateUnit, BigDecimal bagCount, Stock stock,
                        List<String> addedRuleIds, List<PurchaseInput.LineChoice> lines) {

    public SaleInput {
        rateUnit = Objects.requireNonNullElse(rateUnit, RateUnit.PER_QUINTAL);
        addedRuleIds = List.copyOf(Objects.requireNonNullElse(addedRuleIds, List.of()));
        lines = List.copyOf(Objects.requireNonNullElse(lines, List.of()));
    }

    /**
     * The godown + crop holding (Data Model 7.6, stock_balances).
     *
     * @param valueRs its total value; selling all of it takes all of the value (StockValuation)
     */
    public record Stock(BigDecimal availableKg, BigDecimal avgCostPerKg, BigDecimal valueRs) {
    }
}
