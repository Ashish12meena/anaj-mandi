package com.mandi.domain.calculation;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.mandi.domain.enums.ChargeTreatment;
import com.mandi.domain.enums.RateUnit;
import com.mandi.domain.policy.StockValuation;

/**
 * The sale calculation, PRD 14.4 step by step, with exact decimals (Data Model 11.2):
 *
 * <ol>
 *   <li>gross sale amount = quantity in the rate unit x rate;</li>
 *   <li>net receivable = gross - lines deducted from the client bill;</li>
 *   <li>cost of goods = quantity x the godown + crop's average cost per kg (all of the value when the
 *       sale takes everything left, {@link StockValuation});</li>
 *   <li>margin = net receivable - cost of goods - firm-paid lines.</li>
 * </ol>
 *
 * <p>Step for step the twin of {@code previewSale} in
 * {@code frontend/src/features/sales/calculation/saleCalculation.ts}: both must pass every case in
 * {@code calc-test-cases/sale} (SharedSaleCasesTest). Change both together.
 *
 * <p>Charge lines use the purchase bases (PRD 5.4) on the sale quantity; a sale has one vehicle.
 * Money is rounded to Rs 0.01 half up. Pure: no database, no clock.
 */
public final class SaleCalculator {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private SaleCalculator() {
    }

    public static SaleCalculation calculate(SaleSettings settings, SaleInput input) {
        List<String> missing = new ArrayList<>();
        BigDecimal qty = positive(input.quantityKg());
        BigDecimal rate = positive(input.rate());
        SaleInput.Stock stock = input.stock();
        if (qty == null) {
            missing.add("quantity");
        }
        if (rate == null) {
            missing.add("rate");
        }
        if (stock == null) {
            missing.add("stock");
        }
        BigDecimal stockAfter = qty != null && stock != null ? stock.availableKg().subtract(qty) : null;
        if (qty == null || rate == null) {
            return new SaleCalculation(List.copyOf(missing), false, qty, null, List.of(), List.of(), List.of(),
                    BigDecimal.ZERO, BigDecimal.ZERO, null, null, null, stockAfter);
        }

        // 1. Gross sale amount
        PurchaseCalculation.Rounded gross = money(input.rateUnit() == RateUnit.PER_QUINTAL
                ? qty.divide(HUNDRED).multiply(rate) : qty.multiply(rate));

        // Charge lines (PRD 14.3), the purchase bases on the sale quantity
        BigDecimal bags = input.bagCount();
        List<PurchaseCalculation.Line> invoice = new ArrayList<>();
        List<PurchaseCalculation.Line> firm = new ArrayList<>();
        List<PurchaseCalculation.Line> other = new ArrayList<>();
        for (PurchaseSettings.Charge charge : settings.charges()) {
            if (!charge.autoApply() && !input.addedRuleIds().contains(charge.id())) {
                continue;
            }
            BigDecimal r = charge.rate();
            BigDecimal base;
            BigDecimal amount;
            switch (charge.basis()) {
                case PER_QUINTAL -> { base = qty.divide(HUNDRED); amount = base.multiply(r); }
                case PER_KG -> { base = qty; amount = base.multiply(r); }
                case PER_BAG -> { base = bags == null ? BigDecimal.ZERO : bags; amount = base.multiply(r); }
                case PER_VEHICLE -> { base = BigDecimal.ONE; amount = r; }
                case PERCENT -> { base = gross.value(); amount = base.multiply(r).divide(HUNDRED); }
                case FIXED -> { base = null; amount = r; }
                default -> throw new IllegalStateException("Unknown basis " + charge.basis());
            }
            PurchaseCalculation.Rounded calculated = money(amount);
            PurchaseInput.LineChoice choice = input.lines().stream()
                    .filter(l -> charge.id().equals(l.ruleId())).findFirst().orElse(null);
            BigDecimal override = choice == null ? null : choice.overrideAmount();
            boolean removed = choice != null && choice.removed();
            BigDecimal finalAmount = removed ? BigDecimal.ZERO : override != null ? override : calculated.value();
            PurchaseCalculation.Line line = new PurchaseCalculation.Line(charge, base, calculated, removed,
                    !removed && override != null, choice == null ? null : choice.overrideReason(), finalAmount, false);
            if (charge.treatment() == ChargeTreatment.DEDUCT_FROM_INVOICE) {
                invoice.add(line);
            } else if (charge.treatment() == ChargeTreatment.FIRM_PAYS) {
                firm.add(line);
            } else {
                other.add(line);
            }
        }
        BigDecimal invoiceTotal = sum(invoice);
        BigDecimal firmTotal = sum(firm);

        // 2. Net receivable; 3. cost of goods; 4. margin. "Other party" lines have no money effect.
        BigDecimal netReceivable = gross.value().subtract(invoiceTotal);
        BigDecimal costOfGoods = stock == null ? null
                : StockValuation.outValue(qty, stock.availableKg(), stock.valueRs(), stock.avgCostPerKg());
        BigDecimal margin = costOfGoods == null ? null : netReceivable.subtract(costOfGoods).subtract(firmTotal);
        boolean insufficient = stock != null && qty.compareTo(stock.availableKg()) > 0;

        return new SaleCalculation(List.copyOf(missing), insufficient, qty, gross, List.copyOf(invoice), List.copyOf(firm),
                List.copyOf(other), invoiceTotal, firmTotal, netReceivable, costOfGoods, margin, stockAfter);
    }

    private static BigDecimal positive(BigDecimal value) {
        return value != null && value.signum() > 0 ? value : null;
    }

    private static PurchaseCalculation.Rounded money(BigDecimal value) {
        return new PurchaseCalculation.Rounded(value, CalcRounding.DEFAULT_MONEY.apply(value));
    }

    private static BigDecimal sum(List<PurchaseCalculation.Line> lines) {
        return lines.stream().map(PurchaseCalculation.Line::finalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
