package com.mandi.api.v1.mandi.dto.request;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;

/** @param from the first day without the rule; its last day is the day before */
public record EndRuleRequest(@NotNull LocalDate from) {
}
