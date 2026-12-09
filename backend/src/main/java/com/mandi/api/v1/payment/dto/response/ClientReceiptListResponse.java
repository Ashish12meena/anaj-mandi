package com.mandi.api.v1.payment.dto.response;

import java.util.List;

import com.mandi.domain.enums.MembershipRole;

/**
 * One page of the client receipt register, newest first; {@code page} is 1-based.
 * {@code totalAmount}: the active receipts matching the filters, on all pages.
 */
public record ClientReceiptListResponse(MembershipRole myRole, List<ClientReceiptResponse> items, long total, int page,
                                        int size, String totalAmount) {
}
