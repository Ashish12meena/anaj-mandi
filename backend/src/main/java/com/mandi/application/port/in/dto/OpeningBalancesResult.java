package com.mandi.application.port.in.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.ExpenseCategoryKey;
import com.mandi.domain.enums.MembershipRole;

/**
 * The opening balances screen (PRD 16).
 *
 * @param open    the go-live date is not locked: entries can still be added and cancelled
 * @param entries active and cancelled, oldest first
 */
public record OpeningBalancesResult(MembershipRole myRole, LocalDate goLiveDate, LocalDate lockDate, boolean open,
                                    List<OpeningBalanceResult> entries, List<Category> expenseCategories) {

    /** An expense category for unpaid expenses; seeded ones are translated from {@code key}. */
    public record Category(UUID id, String nameEn, String nameHi, ExpenseCategoryKey key, boolean isActive) {
    }
}
