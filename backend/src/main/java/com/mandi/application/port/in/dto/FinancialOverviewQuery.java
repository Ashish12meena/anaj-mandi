package com.mandi.application.port.in.dto;

import java.time.LocalDate;

/** @param asOf default: today; not later than today */
public record FinancialOverviewQuery(Long firmId, Long actorUserId, LocalDate asOf) {
}
