package com.mandi.api.v1.payment.dto.response;

import java.util.List;

import com.mandi.domain.enums.MembershipRole;

/**
 * One page of the farmer payment register, newest first; {@code page} is 1-based.
 * {@code totalAmount}: the active payments matching the filters, on all pages.
 */
public record FarmerPaymentListResponse(MembershipRole myRole, List<FarmerPaymentResponse> items, long total, int page,
                                        int size, String totalAmount) {
}
