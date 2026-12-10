package com.mandi.api.v1.purchase.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.AllocationStatus;
import com.mandi.domain.enums.BagWeightSource;
import com.mandi.domain.enums.ChargeBasis;
import com.mandi.domain.enums.ChargeTreatment;
import com.mandi.domain.enums.DocumentStatus;
import com.mandi.domain.enums.ExpensePaymentStatus;
import com.mandi.domain.enums.PaymentStatus;
import com.mandi.domain.enums.RateUnit;
import com.mandi.domain.enums.RecordStatus;
import com.mandi.domain.enums.StockStatus;
import com.mandi.domain.enums.WeightInputMode;

/**
 * One purchase (PRD 9, 10.1). Decimals are strings. A draft's results are its last preview and
 * may be null; {@code choices} gives back the charge changes as saved, so a draft opens as left.
 */
public record PurchaseResponse(UUID id, String purchaseNo, String financialYear, LocalDate purchaseDate,
                               DocumentStatus status, StockStatus stockStatus, PaymentStatus paymentStatus,
                               Ref mandi, Farmer farmer, Ref crop, Godown godown,
                               String variety, String moisturePercent, String qualityNote, String lotRef,
                               String vehicleNo, int vehicleCount, String weighmentRef, String notes,
                               WeightInputMode weightMode, Integer bagCount, String bagWeightKg,
                               BagWeightSource bagWeightSource, String extraWeightKg, String actualWeightKg,
                               Rounded grossWeightKg, Rounded weightDeductionKg, Rounded netWeightKg,
                               String amountWeightKg, String rate, RateUnit rateUnit, Rounded grossAmount,
                               String farmerDeductionsTotal, String firmChargesTotal, Rounded netPayable,
                               String costPerKg, boolean partBagCounted, String chargeBagCount,
                               List<Line> lines, Choices choices, String paidAmount, String deductedAmount,
                               String outstanding,
                               List<Receipt> receipts, List<Allocation> allocations, List<LinkedExpense> expenses,
                               String createdByName, Instant createdAt, String confirmedByName, Instant confirmedAt,
                               String cancelledByName, Instant cancelledAt, String cancelReason, boolean editable,
                               boolean locked) {

    public record Ref(UUID id, String nameEn, String nameHi) {
    }

    public record Farmer(UUID id, String name, String villageCity, String mobile) {
    }

    public record Godown(UUID id, String name) {
    }

    public record Rounded(String unrounded, String value) {
    }

    public record Line(String key, UUID ruleId, String nameEn, String nameHi, ChargeBasis basis, String rate,
                       ChargeTreatment treatment, UUID expenseCategoryId, boolean autoApply, boolean oneOff,
                       String base, String calculatedUnrounded, String calculated, boolean removed,
                       boolean overridden, String overrideAmount, String overrideReason, String finalAmount,
                       boolean includesPartBag) {
    }

    public record Choices(List<UUID> addedRuleIds, List<OneOff> oneOffs, List<LineChoice> lines) {
    }

    public record OneOff(String key, String nameEn, String nameHi, String amount, ChargeTreatment treatment,
                         UUID expenseCategoryId) {
    }

    public record LineChoice(String ruleId, boolean removed, String overrideAmount, String overrideReason) {
    }

    public record Receipt(UUID id, LocalDate receiptDate, Godown godown, String quantityKg, Integer bagCount,
                          String notes, RecordStatus status, String cancelReason) {
    }

    public record Allocation(UUID paymentId, String voucherNo, LocalDate paymentDate, String amount,
                             AllocationStatus status) {
    }

    public record LinkedExpense(UUID id, String voucherNo, LocalDate expenseDate, String categoryNameEn,
                                String categoryNameHi, String amount, ExpensePaymentStatus paymentStatus,
                                RecordStatus status) {
    }
}
