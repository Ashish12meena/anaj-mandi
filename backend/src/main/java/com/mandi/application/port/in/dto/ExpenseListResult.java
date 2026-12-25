package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * One page of the expense register.
 *
 * @param totalAmount  the active expenses among all that match (cancelled ones cost nothing)
 * @param unpaidAmount the active unpaid ones among all that match
 */
public record ExpenseListResult(List<ExpenseResult> items, long total, int page, int size,
                                BigDecimal totalAmount, BigDecimal unpaidAmount, long unpaidCount) {
}
