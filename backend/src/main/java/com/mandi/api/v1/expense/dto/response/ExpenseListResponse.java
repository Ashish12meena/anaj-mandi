package com.mandi.api.v1.expense.dto.response;

import java.util.List;

import com.mandi.domain.enums.MembershipRole;

/**
 * One page of the expense register, newest first; {@code page} is 1-based. Over all that match the
 * filters: {@code totalAmount} of the active expenses, and the amount and number of active unpaid ones.
 */
public record ExpenseListResponse(MembershipRole myRole, List<ExpenseResponse> items, long total, int page, int size,
                                  String totalAmount, String unpaidAmount, long unpaidCount) {
}
