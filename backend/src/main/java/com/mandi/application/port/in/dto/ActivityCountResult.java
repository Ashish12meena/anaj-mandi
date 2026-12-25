package com.mandi.application.port.in.dto;

import java.math.BigDecimal;

import com.mandi.domain.enums.AuditActivity;

/** @param value total amount of these records, without the ones cancelled since; null when there is none */
public record ActivityCountResult(AuditActivity activity, long count, BigDecimal value) {
}
