package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.AdjustmentRequestStatus;

/**
 * An additional deduction from a farmer (PRD 12.4-12.6) and where it stands.
 *
 * @param purchase      the purchase it settles part of, or null
 * @param effectiveDate the date it was posted on, once approved
 */
public record DeductionResult(UUID id, LocalDate requestDate, FarmerPaymentResult.Farmer farmer, Bill purchase,
                              BigDecimal amount, String reason, AdjustmentRequestStatus status, String requestedBy,
                              Instant requestedAt, String decidedBy, Instant decidedAt, String decisionNote,
                              LocalDate effectiveDate, String cancelledBy, Instant cancelledAt, String cancelReason) {

    public record Bill(UUID id, String number) {
    }
}
