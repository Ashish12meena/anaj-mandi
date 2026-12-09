package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.DocumentStatus;
import com.mandi.domain.enums.PaymentStatus;
import com.mandi.domain.enums.RateUnit;

/**
 * One sale with everything its screen and bill show (PRD 14). A draft's results are its last
 * preview and may be null; a confirmed or cancelled sale has them all.
 *
 * @param stock        the godown + crop holding the draft was last worked out with; for a confirmed
 *                     sale, the one it was costed against
 * @param costPerKg    the godown + crop average cost at confirmation; null for a draft
 * @param lines        the charge lines in order: deducted from the bill, paid by the firm, other party
 * @param choices      the user's charge changes as saved, so a draft opens again as it was left
 * @param paidAmount   settled by active receipt allocations
 * @param outstanding  net receivable less paid; null for a draft or cancelled sale
 * @param editable     a draft this user may change or delete (its creator, or an owner)
 * @param locked       the sale date is on or before the lock date: nothing about it may change
 */
public record SaleResult(UUID id, String saleNo, String financialYear, LocalDate saleDate, DocumentStatus status,
                         PaymentStatus paymentStatus, Client client, PurchaseResult.Ref crop, PurchaseResult.Godown godown,
                         PurchaseResult.Ref mandi, Integer bagCount, String vehicleNo, String clientRef, String notes,
                         BigDecimal quantityKg, BigDecimal rate, RateUnit rateUnit, PurchaseResult.Rounded grossAmount,
                         BigDecimal invoiceDeductionsTotal, BigDecimal firmChargesTotal, BigDecimal netReceivable,
                         SaleSettingsResult.Stock stock, BigDecimal costPerKg, BigDecimal costOfGoods, BigDecimal margin,
                         List<PurchaseResult.Line> lines, PurchaseResult.Choices choices, BigDecimal paidAmount,
                         BigDecimal outstanding, List<PurchaseResult.Allocation> allocations,
                         List<PurchaseResult.LinkedExpense> expenses, String createdByName, Instant createdAt,
                         String confirmedByName, Instant confirmedAt, String cancelledByName, Instant cancelledAt,
                         String cancelReason, boolean editable, boolean locked) {

    public record Client(UUID id, String name, String villageCity, String mobile) {
    }
}
