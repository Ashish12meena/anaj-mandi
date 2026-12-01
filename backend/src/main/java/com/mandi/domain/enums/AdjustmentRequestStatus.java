package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * Status of an additional deduction request (PRD 21).
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (farmer_adjustment_requests.status).
 */
public enum AdjustmentRequestStatus {
    PENDING,
    APPROVED,
    REJECTED,
    CANCELLED;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = AdjustmentRequestStatus.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<AdjustmentRequestStatus> {
        public JpaConverter() {
            super(AdjustmentRequestStatus.class);
        }
    }
}
