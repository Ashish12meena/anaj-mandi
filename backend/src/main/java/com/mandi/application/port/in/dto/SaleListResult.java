package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.DocumentStatus;
import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.PaymentStatus;
import com.mandi.domain.enums.RateUnit;

/** One page of the sale register, newest first. Amounts of a draft are its last preview (may be null). */
public record SaleListResult(MembershipRole role, List<Item> items, long total, int page, int size) {

    /**
     * @param editable    a draft this user may change or delete (its creator, or an owner)
     * @param outstanding net receivable less what receipts settled; null for a draft or cancelled sale
     * @param margin      null for a draft
     */
    public record Item(UUID id, String saleNo, LocalDate saleDate, DocumentStatus status, PaymentStatus paymentStatus,
                       SaleResult.Client client, PurchaseResult.Ref crop, PurchaseResult.Godown godown,
                       BigDecimal quantityKg, BigDecimal rate, RateUnit rateUnit, BigDecimal grossAmount,
                       BigDecimal invoiceDeductionsTotal, BigDecimal netReceivable, BigDecimal margin,
                       BigDecimal outstanding, boolean editable) {
    }
}
