package com.mandi.application.port.in.dto;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Approving a pending deduction.
 *
 * @param effectiveDate optional: the date it is posted on; the request date when left out. Needed when
 *                      the request date is in a locked period (PRD 12.6).
 */
public record ApproveDeductionCommand(Long firmId, Long actorUserId, UUID deductionId, LocalDate effectiveDate, String note) {
}
