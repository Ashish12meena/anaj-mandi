package com.mandi.domain.calculation;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * The result of {@link SaleCalculator}: the four figures of PRD 14.4 and the lines behind them. The
 * same shape as {@code SalePreview} in the TypeScript engine. A null figure could not be worked out
 * because an input is missing ({@link #missing} says which).
 *
 * @param missing           what still has to be typed or chosen: quantity, rate, stock (godown and crop)
 * @param insufficientStock the quantity is more than the godown holds of this crop (PRD 14.5)
 * @param invoiceLines      deducted from the client bill
 * @param firmLines         paid by the firm (one linked expense each)
 * @param otherLines        paid by another party: recorded, no money effect
 * @param stockAfterKg      what the godown holds after this sale; negative when there is not enough
 */
public record SaleCalculation(List<String> missing, boolean insufficientStock, BigDecimal quantityKg,
                              PurchaseCalculation.Rounded grossAmount, List<PurchaseCalculation.Line> invoiceLines,
                              List<PurchaseCalculation.Line> firmLines, List<PurchaseCalculation.Line> otherLines,
                              BigDecimal invoiceDeductionsTotal, BigDecimal firmChargesTotal, BigDecimal netReceivable,
                              BigDecimal costOfGoods, BigDecimal margin, BigDecimal stockAfterKg) {

    public List<PurchaseCalculation.Line> allLines() {
        List<PurchaseCalculation.Line> all = new ArrayList<>(invoiceLines);
        all.addAll(firmLines);
        all.addAll(otherLines);
        return all;
    }

    /** Everything a sale needs to be confirmed has been typed and worked out. */
    public boolean complete() {
        return missing.isEmpty() && grossAmount != null && netReceivable != null && costOfGoods != null && margin != null;
    }
}
