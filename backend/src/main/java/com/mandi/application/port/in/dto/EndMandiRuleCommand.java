package com.mandi.application.port.in.dto;

import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.MandiRuleKind;

/**
 * Stop a rule: {@code from} is the first day without it; its last day is the day before.
 */
public record EndMandiRuleCommand(
        Long actorUserId,
        Long firmId,
        UUID mandiId,
        MandiRuleKind kind,
        UUID ruleId,
        LocalDate from) {
}
