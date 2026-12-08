package com.mandi.domain.calculation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

import com.mandi.domain.enums.RoundingMethod;
import com.mandi.domain.enums.RoundingTarget;

/**
 * Rounds a value to a precision such as 1, 0.5 or 0.01: round(value / precision) x precision
 * (PRD 5.6, Tech Stack 6.2). "Up" and "down" are towards +/- infinity, as in the TypeScript engine
 * (decimal.js ROUND_CEIL / ROUND_FLOOR); every value here is zero or more.
 */
public record CalcRounding(BigDecimal precision, RoundingMethod method) {

    /** PRD 5.6, when no rule exists: weights keep 3 decimals (grams). */
    public static final CalcRounding DEFAULT_WEIGHT = new CalcRounding(new BigDecimal("0.001"), RoundingMethod.HALF_UP);
    /** PRD 5.6, when no rule exists: money to Rs 0.01, half up. */
    public static final CalcRounding DEFAULT_MONEY = new CalcRounding(new BigDecimal("0.01"), RoundingMethod.HALF_UP);

    public CalcRounding {
        Objects.requireNonNull(precision, "precision");
        Objects.requireNonNull(method, "method");
        if (precision.signum() <= 0) {
            throw new IllegalArgumentException("A rounding precision is more than zero: " + precision);
        }
    }

    /** The default for a value that has no rule. */
    public static CalcRounding defaultFor(RoundingTarget target) {
        return switch (target) {
            case BAG_WEIGHT, GROSS_WEIGHT, WEIGHT_DEDUCTION, NET_WEIGHT -> DEFAULT_WEIGHT;
            case CHARGE_AMOUNT, GROSS_AMOUNT, NET_PAYABLE -> DEFAULT_MONEY;
        };
    }

    public BigDecimal apply(BigDecimal value) {
        RoundingMode mode = switch (method) {
            case HALF_UP -> RoundingMode.HALF_UP;
            case HALF_DOWN -> RoundingMode.HALF_DOWN;
            case UP -> RoundingMode.CEILING;
            case DOWN -> RoundingMode.FLOOR;
        };
        // divide(divisor, 0, mode) rounds the exact quotient once: no double rounding.
        return value.divide(precision, 0, mode).multiply(precision);
    }
}
