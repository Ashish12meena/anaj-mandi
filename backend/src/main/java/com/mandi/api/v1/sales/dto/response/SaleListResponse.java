package com.mandi.api.v1.sales.dto.response;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.api.v1.purchase.dto.response.PurchaseResponse;
import com.mandi.domain.enums.DocumentStatus;
import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.PaymentStatus;
import com.mandi.domain.enums.RateUnit;

/** One page of the sale register, newest first; {@code page} is 1-based. */
public record SaleListResponse(MembershipRole myRole, List<Item> items, long total, int page, int size) {

    public record Item(UUID id, String saleNo, LocalDate saleDate, DocumentStatus status, PaymentStatus paymentStatus,
                       SaleResponse.Client client, PurchaseResponse.Ref crop, PurchaseResponse.Godown godown,
                       String quantityKg, String rate, RateUnit rateUnit, String grossAmount,
                       String invoiceDeductionsTotal, String netReceivable, String margin, String outstanding,
                       boolean editable) {
    }
}
