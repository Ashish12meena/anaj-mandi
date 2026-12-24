package com.mandi.domain.calculation;

import java.math.BigDecimal;
import java.util.List;

import com.mandi.domain.enums.BagWeightSource;

/**
 * The result of {@link PurchaseCalculator}: every step of PRD 9.4. The same shape as
 * {@code PurchasePreview} in the TypeScript engine. A null step could not be worked out because
 * an input is missing ({@link #missing} says which).
 *
 * @param missing        what still has to be typed: actualWeight, bagCount, bagWeight,
 *                       bagCountForRules, rate
 * @param bagCount       full bags: as typed, or worked out from the actual weight; null when unknown
 * @param extraWeight    part-bag weight included in the gross weight; null when none
 * @param chargeBagCount bags used for per-bag charges: full bags, +1 when the part bag counts
 */
public record PurchaseCalculation(List<String> missing, BagWeight bagWeight, BigDecimal bagCount, BigDecimal extraWeight,
                                  boolean partBagCounted, BigDecimal chargeBagCount, Rounded grossWeight,
                                  Rounded weightDeduction, Rounded netWeight, BigDecimal amountWeight,
                                  Rounded grossAmount, List<Line> farmerLines, List<Line> firmLines,
                                  BigDecimal farmerDeductionsTotal, BigDecimal firmChargesTotal, Rounded netPayable) {

    /** Both values are kept and shown (PRD 5.6). */
    public record Rounded(BigDecimal unrounded, BigDecimal value) {
        public boolean rounded() {
            return unrounded.compareTo(value) != 0;
        }
    }

    public record BagWeight(BigDecimal value, BagWeightSource source) {
    }

    /**
     * One charge line (PRD 9.5).
     *
     * @param base            qtl, kg, bags, vehicles, or Rs for a percent; null for a fixed amount
     * @param finalAmount     0 when removed, the override when overridden, else the calculated amount
     * @param includesPartBag a per-bag line whose bag count includes the part-filled bag
     */
    public record Line(PurchaseSettings.Charge charge, BigDecimal base, Rounded calculated, boolean removed,
                       boolean overridden, String overrideReason, BigDecimal finalAmount, boolean includesPartBag) {
    }

    public List<Line> allLines() {
        java.util.List<Line> all = new java.util.ArrayList<>(farmerLines);
        all.addAll(firmLines);
        return all;
    }

    /** Everything a purchase needs to be confirmed has been typed and worked out. */
    public boolean complete() {
        return missing.isEmpty() && netWeight != null && grossAmount != null && netPayable != null;
    }
}
