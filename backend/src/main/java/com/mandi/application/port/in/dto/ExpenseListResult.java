package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.util.List;

import com.mandi.domain.enums.MembershipRole;

/**
 * One page of the expense register.
 *
 * @param totalAmount  the active expenses among all that match (cancelled ones cost nothing)
 * @param unpaidAmount the active unpaid ones among all that match
 */
public record ExpenseListResult(MembershipRole role, List<ExpenseResult> items, long total, int page, int size,
                                BigDecimal totalAmount, BigDecimal unpaidAmount, long unpaidCount) {
}
