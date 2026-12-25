package com.mandi.api.v1.payment.dto.response;

import java.util.List;

/**
 * One page of the farmer payment register, newest first; {@code page} is 1-based.
 * {@code totalAmount}: the active payments matching the filters, on all pages.
 */
public record FarmerPaymentListResponse(List<FarmerPaymentResponse> items, long total, int page,
                                        int size, String totalAmount) {
}
