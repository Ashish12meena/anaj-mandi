package com.mandi.application.port.in.dto;

import java.time.LocalDate;
import java.util.UUID;

/** @param from first day shown (null: from the start); @param to last day shown (null: up to the latest entry) */
public record MoneyAccountBookQuery(Long firmId, Long actorUserId, UUID accountId, LocalDate from, LocalDate to) {
}
