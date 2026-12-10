package com.mandi.api.v1.payment.dto.response;

import java.util.List;

import com.mandi.domain.enums.MembershipRole;

/**
 * One page of the deduction register, newest first; {@code page} is 1-based. {@code pendingCount} and
 * {@code pendingAmount} are the firm's pending requests, whatever the filters.
 */
public record DeductionListResponse(MembershipRole myRole, List<DeductionResponse> items, long total, int page, int size,
                                    long pendingCount, String pendingAmount) {
}
