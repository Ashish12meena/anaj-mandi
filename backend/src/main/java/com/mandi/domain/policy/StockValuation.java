package com.mandi.domain.policy;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * What stock going out of a godown is worth (PRD 11.3, 14.4): quantity x the godown + crop's
 * average cost per kg, to the paisa (half up). Taking out everything that is left takes its whole
 * value instead, so the godown never keeps a few paise against zero kg.
 *
 * <p>The sale calculation (cost of goods) and the stock ledger (the movement out) both use this,
 * so the bill's cost of goods and the stock register always agree.
 */
public final class StockValuation {

    private StockValuation() {
    }

    /**
     * @param quantityKg   going out, above zero
     * @param heldKg       in the godown now
     * @param heldValue    its value now
     * @param avgCostPerKg its average cost per kg now
     */
    public static BigDecimal outValue(BigDecimal quantityKg, BigDecimal heldKg, BigDecimal heldValue, BigDecimal avgCostPerKg) {
        if (heldKg != null && heldValue != null && quantityKg.compareTo(heldKg) == 0) {
            return heldValue.setScale(2, RoundingMode.HALF_UP);
        }
        return quantityKg.multiply(avgCostPerKg).setScale(2, RoundingMode.HALF_UP);
    }
}
