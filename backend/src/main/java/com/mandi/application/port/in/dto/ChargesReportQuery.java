package com.mandi.application.port.in.dto;

import java.time.LocalDate;

/** @param sale true for sale charges, false for purchase charges */
public record ChargesReportQuery(Long firmId, Long actorUserId, LocalDate from, LocalDate to, boolean sale) {
}
