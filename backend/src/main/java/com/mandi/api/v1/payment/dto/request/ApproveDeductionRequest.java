package com.mandi.api.v1.payment.dto.request;

import java.time.LocalDate;

import jakarta.validation.constraints.Size;

/**
 * Approving a pending deduction.
 *
 * @param effectiveDate optional: the date it is posted on, when the request date is locked
 */
public record ApproveDeductionRequest(LocalDate effectiveDate, @Size(max = 500) String note) {
}
