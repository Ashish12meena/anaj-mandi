package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.util.List;

import com.mandi.domain.enums.MembershipRole;

/**
 * One page of the farmer payment register, newest first.
 *
 * @param totalAmount what the active payments matching the filters add up to, on every page
 */
public record FarmerPaymentListResult(MembershipRole role, List<FarmerPaymentResult> items, long total, int page,
                                      int size, BigDecimal totalAmount) {
}
