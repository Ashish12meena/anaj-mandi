package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * Purchase weight from bag count x bag weight, or the actual weighed total.
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (purchases.weight_input_mode).
 */
public enum WeightInputMode {
    BAGS,
    ACTUAL;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = WeightInputMode.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<WeightInputMode> {
        public JpaConverter() {
            super(WeightInputMode.class);
        }
    }
}
