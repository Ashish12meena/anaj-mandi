package com.mandi.application.port.in.dto;

import java.time.LocalDate;

/**
 * A report period; both dates inclusive.
 *
 * @param from default: the firm's go-live date
 * @param to   default: today
 */
public record ReportPeriodQuery(Long firmId, Long actorUserId, LocalDate from, LocalDate to) {
}
