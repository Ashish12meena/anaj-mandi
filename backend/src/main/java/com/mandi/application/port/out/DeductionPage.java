package com.mandi.application.port.out;

import java.math.BigDecimal;
import java.util.List;

import com.mandi.domain.entity.money.FarmerAdjustmentRequest;

/**
 * One page of additional deductions, with the pending ones of the whole firm (for the owner's
 * "awaiting approval" count, whatever the filters).
 */
public record DeductionPage(List<FarmerAdjustmentRequest> items, long total, long pendingCount, BigDecimal pendingAmount) {
}
