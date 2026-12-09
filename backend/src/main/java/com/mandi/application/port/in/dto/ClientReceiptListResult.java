package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.util.List;

import com.mandi.domain.enums.MembershipRole;

/**
 * One page of the client receipt register, newest first.
 *
 * @param totalAmount what the active receipts matching the filters add up to, on every page
 */
public record ClientReceiptListResult(MembershipRole role, List<ClientReceiptResult> items, long total, int page,
                                      int size, BigDecimal totalAmount) {
}
