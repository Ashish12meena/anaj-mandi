package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.DocumentStatus;
import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.PaymentStatus;
import com.mandi.domain.enums.RateUnit;
import com.mandi.domain.enums.StockStatus;

/** One page of the purchase register, newest first. Amounts of a draft are its last preview (may be null). */
public record PurchaseListResult(MembershipRole role, List<Item> items, long total, int page, int size) {

    /**
     * @param editable    a draft this user may change or delete (its creator, or an owner)
     * @param outstanding net payable less what payments settled; null for a draft or cancelled purchase
     */
    public record Item(UUID id, String purchaseNo, LocalDate purchaseDate, DocumentStatus status,
                       PaymentStatus paymentStatus, StockStatus stockStatus, PurchaseResult.Ref mandi,
                       PurchaseResult.Farmer farmer, PurchaseResult.Ref crop, BigDecimal netWeightKg, BigDecimal rate,
                       RateUnit rateUnit, BigDecimal grossAmount, BigDecimal farmerDeductionsTotal,
                       BigDecimal netPayable, BigDecimal outstanding, boolean editable) {
    }
}
