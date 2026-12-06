package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * When the loose weight of a part-filled bag counts as one more bag for per-bag charges
 * (mandi setting, owner review 1 Dec 2026). The per-bag weight deduction always uses full bags.
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (mandis.part_bag_mode, firm_mandis.part_bag_mode).
 */
public enum PartBagMode {
    /** Never counts. */
    NEVER,
    /** Counts at any weight. */
    ANY_WEIGHT,
    /** Counts only when the loose weight is at least part_bag_min_kg. */
    FROM_KG;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = PartBagMode.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<PartBagMode> {
        public JpaConverter() {
            super(PartBagMode.class);
        }
    }
}
