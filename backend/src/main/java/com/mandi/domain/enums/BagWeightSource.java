package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * Where the bag weight of a purchase came from (PRD 5.7).
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (purchases.bag_weight_source).
 */
public enum BagWeightSource {
    TRANSACTION,
    MANDI_CROP,
    CROP,
    MANUAL;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = BagWeightSource.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<BagWeightSource> {
        public JpaConverter() {
            super(BagWeightSource.class);
        }
    }
}
