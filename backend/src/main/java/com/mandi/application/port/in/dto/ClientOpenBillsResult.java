package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.PaymentTargetType;

/** Bills clients still owe, oldest first (opening balances, then sales by date). */
public record ClientOpenBillsResult(List<Bill> bills) {

    /**
     * @param ref    the sale's bill number; null for an opening balance
     * @param amount the sale's net receivable, or the opening balance
     */
    public record Bill(UUID id, PaymentTargetType kind, String ref, LocalDate date, BigDecimal amount, BigDecimal paid,
                       BigDecimal outstanding, ClientReceiptResult.Client client) {
    }
}
