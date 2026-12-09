package com.mandi.api.v1.sales.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.api.v1.purchase.dto.response.PurchaseResponse;
import com.mandi.domain.enums.DocumentStatus;
import com.mandi.domain.enums.PaymentStatus;
import com.mandi.domain.enums.RateUnit;

/**
 * One sale (PRD 14). Decimals are strings. A draft's results are its last preview and may be null;
 * its cost of goods and margin are worked out on confirmation. {@code choices} gives back the charge
 * changes as saved, so a draft opens as left. Lines have the purchase's shape.
 *
 * @param stock the godown + crop holding the sale was last worked out with (confirmed: costed against)
 */
public record SaleResponse(UUID id, String saleNo, String financialYear, LocalDate saleDate, DocumentStatus status,
                           PaymentStatus paymentStatus, Client client, PurchaseResponse.Ref crop,
                           PurchaseResponse.Godown godown, PurchaseResponse.Ref mandi, Integer bagCount,
                           String vehicleNo, String clientRef, String notes, String quantityKg, String rate,
                           RateUnit rateUnit, PurchaseResponse.Rounded grossAmount, String invoiceDeductionsTotal,
                           String firmChargesTotal, String netReceivable, SaleSettingsResponse.Stock stock,
                           String costPerKg, String costOfGoods, String margin, List<PurchaseResponse.Line> lines,
                           PurchaseResponse.Choices choices, String paidAmount, String outstanding,
                           List<PurchaseResponse.Allocation> receipts, List<PurchaseResponse.LinkedExpense> expenses,
                           String createdByName, Instant createdAt, String confirmedByName, Instant confirmedAt,
                           String cancelledByName, Instant cancelledAt, String cancelReason, boolean editable,
                           boolean locked) {

    public record Client(UUID id, String name, String villageCity, String mobile) {
    }
}
