package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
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
 * One purchase with everything its screen and bill show (PRD 9, 10.1). A draft's results are its
 * last preview and may be null; a confirmed or cancelled purchase has them all.
 *
 * @param choices     the user's charge changes as saved, so a draft opens again as it was left
 * @param paidAmount     settled by active payment allocations
 * @param deductedAmount taken off by approved additional deductions linked to it (PRD 12.6)
 * @param outstanding    net payable less paid and deducted; null for a draft or cancelled purchase
 * @param editable    a draft this user may change or delete (its creator, or an owner)
 * @param locked      the purchase date is on or before the lock date: nothing about it may change
 */
public record PurchaseResult(UUID id, String purchaseNo, String financialYear, LocalDate purchaseDate,
                             DocumentStatus status, StockStatus stockStatus, PaymentStatus paymentStatus,
                             Ref mandi, Farmer farmer, Ref crop, Godown godown,
                             String variety, BigDecimal moisturePercent, String qualityNote, String lotRef,
                             String vehicleNo, int vehicleCount, String weighmentRef, String notes,
                             WeightInputMode weightMode, Integer bagCount, BigDecimal bagWeightKg,
                             BagWeightSource bagWeightSource, BigDecimal extraWeightKg, BigDecimal actualWeightKg,
                             Rounded grossWeightKg, Rounded weightDeductionKg, Rounded netWeightKg,
                             BigDecimal amountWeightKg, BigDecimal rate, RateUnit rateUnit, Rounded grossAmount,
                             BigDecimal farmerDeductionsTotal, BigDecimal firmChargesTotal, Rounded netPayable,
                             BigDecimal costPerKg, boolean partBagCounted, BigDecimal chargeBagCount,
                             List<Line> lines, Choices choices, BigDecimal paidAmount, BigDecimal deductedAmount,
                             BigDecimal outstanding,
                             List<Receipt> receipts, List<Allocation> allocations, List<LinkedExpense> expenses,
                             String createdByName, Instant createdAt, String confirmedByName, Instant confirmedAt,
                             String cancelledByName, Instant cancelledAt, String cancelReason, boolean editable,
                             boolean locked) {

    /** A mandi or crop: its public id and both names. */
    public record Ref(UUID id, String nameEn, String nameHi) {
    }

    public record Farmer(UUID id, String name, String villageCity, String mobile) {
    }

    public record Godown(UUID id, String name) {
    }

    /** Both values are kept and shown (PRD 5.6). */
    public record Rounded(BigDecimal unrounded, BigDecimal value) {
    }

    /**
     * One charge line (PRD 9.5), as calculated.
     *
     * @param key    the rule's id, or the one-off key
     * @param ruleId null for a one-off line
     * @param base   qtl, kg, bags, vehicles, or Rs for a percent; null for a fixed amount
     */
    public record Line(String key, UUID ruleId, String nameEn, String nameHi, ChargeBasis basis, BigDecimal rate,
                       ChargeTreatment treatment, UUID expenseCategoryId, boolean autoApply, boolean oneOff,
                       BigDecimal base, BigDecimal calculatedUnrounded, BigDecimal calculated, boolean removed,
                       boolean overridden, BigDecimal overrideAmount, String overrideReason, BigDecimal finalAmount,
                       boolean includesPartBag) {
    }

    public record Choices(List<UUID> addedRuleIds, List<SavePurchaseCommand.OneOff> oneOffs,
                          List<SavePurchaseCommand.LineChoice> lines) {
    }

    public record Receipt(UUID id, LocalDate receiptDate, Godown godown, BigDecimal quantityKg, Integer bagCount,
                          String notes, RecordStatus status, String cancelReason) {
    }

    public record Allocation(UUID paymentId, String voucherNo, LocalDate paymentDate, BigDecimal amount,
                             AllocationStatus status) {
    }

    /** An expense made from a firm-paid line (PRD 9.5). */
    public record LinkedExpense(UUID id, String voucherNo, LocalDate expenseDate, String categoryNameEn,
                                String categoryNameHi, BigDecimal amount, ExpensePaymentStatus paymentStatus,
                                RecordStatus status) {
    }
}
