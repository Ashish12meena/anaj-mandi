package com.mandi.application.port.out;

import java.math.BigDecimal;

import com.mandi.domain.enums.AuditActivity;

/**
 * One person's entries of one kind in a period.
 *
 * @param value the amounts of the records behind them that are still valid (not cancelled since); null
 *              for a kind that has no amount, or when none is left
 */
public record ActivityCountRow(long userId, AuditActivity activity, long count, BigDecimal value) {
}
