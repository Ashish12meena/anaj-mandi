package com.mandi.application.port.in.dto;

import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.AdjustmentRequestStatus;

/**
 * Filters of the deduction register; null ones are not applied. Dates are request dates;
 * {@code search} matches the farmer's name or the reason.
 *
 * @param page 1-based; default 1
 * @param size default 50, at most 200
 * @param export every row that matches instead of a page (ExportRows); needs the export permission too
 */
public record DeductionsQuery(Long firmId, Long actorUserId, LocalDate from, LocalDate to, UUID farmerId, UUID purchaseId,
                              AdjustmentRequestStatus status, String search, Integer page, Integer size, boolean export) {
}
