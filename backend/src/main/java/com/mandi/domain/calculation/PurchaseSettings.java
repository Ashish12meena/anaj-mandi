package com.mandi.domain.calculation;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.mandi.domain.enums.AmountWeightBasis;
import com.mandi.domain.enums.BagWeightSource;
import com.mandi.domain.enums.ChargeBasis;
import com.mandi.domain.enums.ChargeTreatment;
import com.mandi.domain.enums.PartBagMode;
import com.mandi.domain.enums.RoundingTarget;
import com.mandi.domain.enums.WeightDeductionBasis;

/**
 * The rules in force for one purchase: firm + mandi + crop on the purchase date (PRD 5.3-5.7, Data
 * Model 11.1). The same shape as {@code PurchaseSettings} in the TypeScript engine.
 *
 * @param bagWeightDefault mandi + crop default, else the firm's crop default; null = must be typed
 * @param charges          every rule that may apply, in display order, automatic or optional, plus any
 *                         one-off lines of this purchase ({@code oneOff})
 * @param rounding         the rule per value; a value without one uses {@link CalcRounding#defaultFor}
 * @param partBag          the firm mandi's part-filled bag rule; null = never counts
 */
public record PurchaseSettings(BagWeightDefault bagWeightDefault, List<WeightDeduction> weightDeductions,
                               AmountWeightBasis amountWeightBasis, List<Charge> charges,
                               Map<RoundingTarget, CalcRounding> rounding, PartBag partBag) {

    public PurchaseSettings {
        weightDeductions = List.copyOf(Objects.requireNonNullElse(weightDeductions, List.of()));
        charges = List.copyOf(Objects.requireNonNullElse(charges, List.of()));
        rounding = Map.copyOf(Objects.requireNonNullElse(rounding, Map.of()));
        amountWeightBasis = Objects.requireNonNullElse(amountWeightBasis, AmountWeightBasis.NET_WEIGHT);
        partBag = Objects.requireNonNullElse(partBag, PartBag.NEVER);
    }

    /** The same settings with more charges after the existing ones (one-off lines). */
    public PurchaseSettings withCharges(List<Charge> more) {
        if (more.isEmpty()) {
            return this;
        }
        List<Charge> all = new java.util.ArrayList<>(charges);
        all.addAll(more);
        return new PurchaseSettings(bagWeightDefault, weightDeductions, amountWeightBasis, all, rounding, partBag);
    }

    public record BagWeightDefault(BigDecimal value, BagWeightSource source) {
    }

    public record WeightDeduction(WeightDeductionBasis basis, BigDecimal value) {
    }

    /**
     * A charge rule, or a one-off line of this purchase.
     *
     * @param id              the rule's public id; a one-off line's own key
     * @param expenseCategory the expense category of a firm-paid line (the category's public id)
     */
    public record Charge(String id, String nameEn, String nameHi, ChargeBasis basis, BigDecimal rate,
                         ChargeTreatment treatment, boolean autoApply, String expenseCategory, boolean oneOff) {
    }

    /** Whether a part-filled bag counts as one more bag for per-bag charges (mandi rule). */
    public record PartBag(PartBagMode mode, BigDecimal minKg) {
        public static final PartBag NEVER = new PartBag(PartBagMode.NEVER, null);
    }
}
