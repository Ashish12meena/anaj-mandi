package com.mandi.application.port.in.dto;

import java.time.LocalDate;

/** The period to look at: business dates (India time), both included; null = today. */
public record ActivityQuery(Long firmId, Long actorUserId, LocalDate from, LocalDate to) {
}
