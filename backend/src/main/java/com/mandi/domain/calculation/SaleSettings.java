package com.mandi.domain.calculation;

import java.util.List;
import java.util.Objects;

/**
 * The sale charges in force for one sale: firm + mandi (+ crop) on the sale date (PRD 14.3), plus
 * the sale's own one-off lines. The same shape as {@code SaleSettings} in the TypeScript engine.
 * A sale without a mandi has no rules, only its one-off lines. Sales have no rounding rules: money
 * is rounded to Rs 0.01 half up (PRD 5.6 default).
 *
 * @param charges every rule that may apply, in display order, automatic or optional. A charge's
 *                treatment is deduct_from_invoice, firm_pays or other_party
 */
public record SaleSettings(List<PurchaseSettings.Charge> charges) {

    public SaleSettings {
        charges = List.copyOf(Objects.requireNonNullElse(charges, List.of()));
    }

    /** The same settings with more charges after the existing ones (one-off lines). */
    public SaleSettings withCharges(List<PurchaseSettings.Charge> more) {
        if (more.isEmpty()) {
            return this;
        }
        List<PurchaseSettings.Charge> all = new java.util.ArrayList<>(charges);
        all.addAll(more);
        return new SaleSettings(all);
    }
}
