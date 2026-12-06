package com.mandi.application.port.in.dto;

/** @param financialYear e.g. "2026-27" */
public record CloseYearCommand(Long actorUserId, Long firmId, String financialYear) {
}
