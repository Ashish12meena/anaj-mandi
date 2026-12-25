package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * One page of the client receipt register, newest first.
 *
 * @param totalAmount what the active receipts matching the filters add up to, on every page
 */
public record ClientReceiptListResult(List<ClientReceiptResult> items, long total, int page,
                                      int size, BigDecimal totalAmount) {
}
