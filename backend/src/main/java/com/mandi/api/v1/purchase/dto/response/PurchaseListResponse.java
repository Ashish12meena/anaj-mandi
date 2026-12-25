package com.mandi.api.v1.purchase.dto.response;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.DocumentStatus;
import com.mandi.domain.enums.PaymentStatus;
import com.mandi.domain.enums.RateUnit;
import com.mandi.domain.enums.StockStatus;

/** One page of the purchase register, newest first; {@code page} is 1-based. */
public record PurchaseListResponse(List<Item> items, long total, int page, int size) {

    public record Item(UUID id, String purchaseNo, String lotRef, LocalDate purchaseDate, DocumentStatus status,
                       PaymentStatus paymentStatus, StockStatus stockStatus, PurchaseResponse.Ref mandi,
                       PurchaseResponse.Farmer farmer, PurchaseResponse.Ref crop, String variety,
                       Integer bagCount, String grossWeightKg, String weightDeductionKg, String netWeightKg, String rate,
                       RateUnit rateUnit, String grossAmount, String farmerDeductionsTotal, String netPayable,
                       String outstanding, boolean editable) {
    }
}
