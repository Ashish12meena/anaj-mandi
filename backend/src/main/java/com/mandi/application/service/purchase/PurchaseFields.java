package com.mandi.application.service.purchase;

import java.math.BigDecimal;
import java.util.List;

import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;

/**
 * Checks on the numbers and text a purchase form sends. Each check adds a violation to the list
 * and returns the clean value, or null when the value is missing or wrong; the use case then
 * throws every violation at once ({@link #throwIfAny}), so the form can mark them all. Sales use
 * the same checks.
 */
public final class PurchaseFields {

    public static final BigDecimal MAX_WEIGHT = new BigDecimal("99999999999.999");
    public static final BigDecimal MAX_AMOUNT = new BigDecimal("999999999999.99");
    public static final BigDecimal MAX_RATE = new BigDecimal("9999999999.9999");
    public static final int MAX_TEXT = 500;

    private PurchaseFields() {
    }

    public static void throwIfAny(List<FieldViolation> problems) {
        if (!problems.isEmpty()) {
            throw ApiException.invalid(problems);
        }
    }

    public static ApiException invalid(String field, FieldErrorCode code, String message) {
        return ApiException.invalid(List.of(new FieldViolation(field, code, message)));
    }

    /**
     * A decimal with at most {@code scale} places between {@code min} and {@code max}; null stays null.
     *
     * @param aboveMin true when the value must be more than {@code min}, not equal to it
     */
    public static BigDecimal decimal(List<FieldViolation> problems, String field, BigDecimal value, int scale, BigDecimal min,
                              boolean aboveMin, BigDecimal max, String message) {
        if (value == null) {
            return null;
        }
        if (value.stripTrailingZeros().scale() > scale) {
            problems.add(new FieldViolation(field, FieldErrorCode.INVALID_FORMAT,
                    "Enter at most " + scale + " decimal places."));
            return null;
        }
        int compared = value.compareTo(min);
        if (compared < 0 || (aboveMin && compared == 0) || value.compareTo(max) > 0) {
            problems.add(new FieldViolation(field, FieldErrorCode.OUT_OF_RANGE, message));
            return null;
        }
        return value.setScale(scale);
    }

    public static Integer whole(List<FieldViolation> problems, String field, Integer value, int min, String message) {
        if (value != null && value < min) {
            problems.add(new FieldViolation(field, FieldErrorCode.OUT_OF_RANGE, message));
            return null;
        }
        return value;
    }

    /** Trimmed, inner spaces collapsed; blank = null. */
    public static String tidy(String text) {
        if (text == null) {
            return null;
        }
        String t = text.strip().replaceAll("\\s+", " ");
        return t.isEmpty() ? null : t;
    }

    /** Free text (notes keep their line breaks); blank = null; at most {@link #MAX_TEXT} characters. */
    public static String text(List<FieldViolation> problems, String field, String value, boolean multiline) {
        String t = multiline ? (value == null || value.isBlank() ? null : value.strip()) : tidy(value);
        if (t != null && t.length() > (multiline ? 2000 : MAX_TEXT)) {
            problems.add(new FieldViolation(field, FieldErrorCode.TOO_LONG, "This is too long."));
            return null;
        }
        return t;
    }
}
