package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.util.List;

import com.mandi.domain.enums.MembershipRole;

/**
 * One page of the deduction register.
 *
 * @param pendingCount  pending requests in the whole firm, whatever the filters
 * @param pendingAmount their amount
 */
public record DeductionListResult(MembershipRole role, List<DeductionResult> items, long total, int page, int size,
                                  long pendingCount, BigDecimal pendingAmount) {
}
