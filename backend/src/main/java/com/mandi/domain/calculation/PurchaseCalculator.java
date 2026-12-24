package com.mandi.domain.calculation;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.mandi.domain.enums.AmountWeightBasis;
import com.mandi.domain.enums.BagWeightSource;
import com.mandi.domain.enums.ChargeBasis;
import com.mandi.domain.enums.ChargeTreatment;
import com.mandi.domain.enums.PartBagMode;
import com.mandi.domain.enums.RateUnit;
import com.mandi.domain.enums.RoundingTarget;
import com.mandi.domain.enums.WeightDeductionBasis;
import com.mandi.domain.enums.WeightInputMode;

/**
 * The purchase calculation, PRD 9.4 step by step, with exact decimals (Data Model 11.1).
 *
 * <p>Step for step the twin of {@code previewPurchase} in
 * {@code frontend/src/features/purchases/calculation/purchaseCalculation.ts}: the screen shows a
 * preview with that one, the server confirms with this one, and both must pass every case in
 * {@code calc-test-cases/purchase} (SharedPurchaseCasesTest). Change both together.
 *
 * <p>Pure: no database, no clock. Rate per bag is not supported (frontend docs/conventions.md Q1).
 */
public final class PurchaseCalculator {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private PurchaseCalculator() {
    }

    public static PurchaseCalculation calculate(PurchaseSettings settings, PurchaseInput input) {
        List<String> missing = new ArrayList<>();
        BigDecimal bags = input.bagCount();
        BigDecimal vehicles = Optional.ofNullable(input.vehicleCount()).orElse(BigDecimal.ONE);
        BigDecimal rate = input.rate();

        // 1. Bag weight: transaction -> mandi + crop -> firm crop -> manual (PRD 5.7)
        PurchaseCalculation.BagWeight bagWeight = null;
        if (input.bagWeightKg() != null) {
            bagWeight = new PurchaseCalculation.BagWeight(round(input.bagWeightKg(), RoundingTarget.BAG_WEIGHT, settings).value(),
                    settings.bagWeightDefault() != null ? BagWeightSource.TRANSACTION : BagWeightSource.MANUAL);
        } else if (settings.bagWeightDefault() != null) {
            bagWeight = new PurchaseCalculation.BagWeight(
                    round(settings.bagWeightDefault().value(), RoundingTarget.BAG_WEIGHT, settings).value(),
                    settings.bagWeightDefault().source());
        }

        // 2. Gross weight (bags mode: bags x bag weight + extra weight of a part-filled bag)
        PurchaseCalculation.Rounded grossWeight = null;
        BigDecimal extra = input.weightMode() == WeightInputMode.BAGS ? input.extraWeightKg() : null;
        BigDecimal extraWeight = extra != null && extra.signum() > 0 ? extra : null;
        if (input.weightMode() == WeightInputMode.ACTUAL) {
            if (input.actualWeightKg() != null) {
                grossWeight = round(input.actualWeightKg(), RoundingTarget.GROSS_WEIGHT, settings);
            } else {
                missing.add("actualWeight");
            }
            // No bags typed: full bags at the bag weight, and what is left over is a part-filled bag.
            if (bags == null && input.actualWeightKg() != null && bagWeight != null && bagWeight.value().signum() > 0) {
                BigDecimal[] split = input.actualWeightKg().divideAndRemainder(bagWeight.value());
                bags = split[0].setScale(0);
                extraWeight = split[1].signum() > 0 ? split[1] : null;
            }
        } else {
            if (bags == null) {
                missing.add("bagCount");
            }
            if (bagWeight == null) {
                missing.add("bagWeight");
            }
            if (bags != null && bagWeight != null) {
                BigDecimal gross = bags.multiply(bagWeight.value()).add(extraWeight == null ? BigDecimal.ZERO : extraWeight);
                grossWeight = round(gross, RoundingTarget.GROSS_WEIGHT, settings);
            }
        }

        // Only charges that apply to this purchase count: an optional per-bag charge not added needs no bags (PRD 9.3).
        List<PurchaseSettings.Charge> applied = settings.charges().stream()
                .filter(c -> c.autoApply() || input.addedRuleIds().contains(c.id()))
                .toList();
        boolean needsBags = settings.weightDeductions().stream().anyMatch(r -> r.basis() == WeightDeductionBasis.PER_BAG_KG)
                || applied.stream().anyMatch(c -> c.basis() == ChargeBasis.PER_BAG);
        if (input.weightMode() == WeightInputMode.ACTUAL && needsBags && bags == null) {
            missing.add("bagCountForRules");
        }

        // Part-filled bag: one more bag for per-bag charges when the mandi rule says so.
        PurchaseSettings.PartBag partBag = settings.partBag();
        boolean partBagCounted = extraWeight != null && (partBag.mode() == PartBagMode.ANY_WEIGHT
                || (partBag.mode() == PartBagMode.FROM_KG
                    && extraWeight.compareTo(Optional.ofNullable(partBag.minKg()).orElse(BigDecimal.ZERO)) >= 0));
        BigDecimal chargeBagCount = bags == null ? null : bags.add(partBagCounted ? BigDecimal.ONE : BigDecimal.ZERO);

        if (rate == null) {
            missing.add("rate");
        }
        if (grossWeight == null) {
            return new PurchaseCalculation(List.copyOf(missing), bagWeight, bags, extraWeight, partBagCounted, chargeBagCount,
                    null, null, null, null, null, List.of(), List.of(), BigDecimal.ZERO, BigDecimal.ZERO, null);
        }

        // 3. Weight deduction
        BigDecimal deduction = BigDecimal.ZERO;
        for (PurchaseSettings.WeightDeduction r : settings.weightDeductions()) {
            BigDecimal v = r.value();
            deduction = deduction.add(switch (r.basis()) {
                case PER_BAG_KG -> bags == null ? BigDecimal.ZERO : bags.multiply(v);
                case PER_QUINTAL_KG -> grossWeight.value().divide(HUNDRED).multiply(v);
                case PERCENT_OF_GROSS -> grossWeight.value().multiply(v).divide(HUNDRED);
            });
        }
        PurchaseCalculation.Rounded weightDeduction = round(deduction, RoundingTarget.WEIGHT_DEDUCTION, settings);

        // 4. Net weight; 5. weight used for the amount
        PurchaseCalculation.Rounded netWeight = round(grossWeight.value().subtract(weightDeduction.value()),
                RoundingTarget.NET_WEIGHT, settings);
        BigDecimal amountWeight = settings.amountWeightBasis() == AmountWeightBasis.NET_WEIGHT
                ? netWeight.value() : grossWeight.value();

        // 6. Gross purchase amount
        PurchaseCalculation.Rounded grossAmount = rate == null ? null : round(
                input.rateUnit() == RateUnit.PER_QUINTAL ? amountWeight.divide(HUNDRED).multiply(rate) : amountWeight.multiply(rate),
                RoundingTarget.GROSS_AMOUNT, settings);

        // 7. Charge lines
        List<PurchaseCalculation.Line> farmerLines = new ArrayList<>();
        List<PurchaseCalculation.Line> firmLines = new ArrayList<>();
        for (PurchaseSettings.Charge charge : applied) {
            BigDecimal r = charge.rate();
            BigDecimal base;
            BigDecimal amount;
            switch (charge.basis()) {
                case PER_QUINTAL -> { base = amountWeight.divide(HUNDRED); amount = base.multiply(r); }
                case PER_KG -> { base = amountWeight; amount = base.multiply(r); }
                case PER_BAG -> { base = chargeBagCount == null ? BigDecimal.ZERO : chargeBagCount; amount = base.multiply(r); }
                case PER_VEHICLE -> { base = vehicles; amount = base.multiply(r); }
                case PERCENT -> { base = grossAmount == null ? BigDecimal.ZERO : grossAmount.value(); amount = base.multiply(r).divide(HUNDRED); }
                case FIXED -> { base = null; amount = r; }
                default -> throw new IllegalStateException("Unknown basis " + charge.basis());
            }
            PurchaseCalculation.Rounded calculated = round(amount, RoundingTarget.CHARGE_AMOUNT, settings);
            PurchaseInput.LineChoice choice = input.lines().stream()
                    .filter(l -> charge.id().equals(l.ruleId())).findFirst().orElse(null);
            BigDecimal override = choice == null ? null : choice.overrideAmount();
            boolean removed = choice != null && choice.removed();
            BigDecimal finalAmount = removed ? BigDecimal.ZERO : override != null ? override : calculated.value();
            PurchaseCalculation.Line line = new PurchaseCalculation.Line(charge, base, calculated, removed,
                    !removed && override != null, choice == null ? null : choice.overrideReason(), finalAmount,
                    charge.basis() == ChargeBasis.PER_BAG && partBagCounted);
            (charge.treatment() == ChargeTreatment.FIRM_PAYS ? firmLines : farmerLines).add(line);
        }
        BigDecimal farmerDeductionsTotal = farmerLines.stream().map(PurchaseCalculation.Line::finalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal firmChargesTotal = firmLines.stream().map(PurchaseCalculation.Line::finalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // 8. Net farmer payable (firm-paid lines do not reduce it, PRD 9.7)
        PurchaseCalculation.Rounded netPayable = grossAmount == null ? null
                : round(grossAmount.value().subtract(farmerDeductionsTotal), RoundingTarget.NET_PAYABLE, settings);

        return new PurchaseCalculation(List.copyOf(missing), bagWeight, bags, extraWeight, partBagCounted, chargeBagCount,
                grossWeight, weightDeduction, netWeight, amountWeight, grossAmount, List.copyOf(farmerLines),
                List.copyOf(firmLines), farmerDeductionsTotal, firmChargesTotal, netPayable);
    }

    private static PurchaseCalculation.Rounded round(BigDecimal value, RoundingTarget target, PurchaseSettings settings) {
        CalcRounding rule = settings.rounding().getOrDefault(target, CalcRounding.defaultFor(target));
        return new PurchaseCalculation.Rounded(value, rule.apply(value));
    }
}
