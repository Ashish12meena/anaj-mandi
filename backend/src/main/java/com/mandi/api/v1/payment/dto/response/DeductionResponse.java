package com.mandi.api.v1.payment.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.AdjustmentRequestStatus;

/**
 * An additional deduction from a farmer (PRD 12.4-12.6). People are given by name.
 *
 * @param purchase      the purchase it settles part of, or null
 * @param effectiveDate the date it was posted on, once approved
 */
public record DeductionResponse(UUID id, LocalDate requestDate, FarmerPaymentResponse.Party farmer, Bill purchase,
                                String amount, String reason, AdjustmentRequestStatus status, String requestedBy,
                                Instant requestedAt, String decidedBy, Instant decidedAt, String decisionNote,
                                LocalDate effectiveDate, String cancelledBy, Instant cancelledAt, String cancelReason) {

    public record Bill(UUID id, String number) {
    }
}
