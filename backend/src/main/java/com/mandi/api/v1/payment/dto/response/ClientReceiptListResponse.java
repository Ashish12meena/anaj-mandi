package com.mandi.api.v1.payment.dto.response;

import java.util.List;

/**
 * One page of the client receipt register, newest first; {@code page} is 1-based.
 * {@code totalAmount}: the active receipts matching the filters, on all pages.
 */
public record ClientReceiptListResponse(List<ClientReceiptResponse> items, long total, int page,
                                        int size, String totalAmount) {
}
