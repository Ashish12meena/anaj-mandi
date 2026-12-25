package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * Why the number of bags in a godown changed while the weight did not (PRD 11.5).
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (stock_bag_corrections.reason).
 */
public enum BagCorrectionReason {
    MERGED,
    /** Split or re-bagged. */
    SPLIT,
    TORN,
    COUNTING_MISTAKE;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = BagCorrectionReason.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<BagCorrectionReason> {
        public JpaConverter() {
            super(BagCorrectionReason.class);
        }
    }
}
