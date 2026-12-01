package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * Why stock was adjusted (PRD 11.5).
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (stock_adjustments.reason).
 */
public enum AdjustmentReason {
    MOISTURE_LOSS,
    DAMAGE,
    COUNT_CORRECTION,
    OTHER;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = AdjustmentReason.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<AdjustmentReason> {
        public JpaConverter() {
            super(AdjustmentReason.class);
        }
    }
}
