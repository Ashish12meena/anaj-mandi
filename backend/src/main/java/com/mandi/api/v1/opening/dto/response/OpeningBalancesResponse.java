package com.mandi.api.v1.opening.dto.response;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.ExpenseCategoryKey;
import com.mandi.domain.enums.MembershipRole;

/**
 * The opening balances screen (PRD 16).
 *
 * @param open    the go-live date is not locked: owners can still add and cancel
 * @param entries active and cancelled, oldest first
 */
public record OpeningBalancesResponse(MembershipRole myRole, LocalDate goLiveDate, LocalDate lockDate, boolean open,
                                      List<OpeningBalanceResponse> entries,
                                      List<CategoryOption> expenseCategories) {

    public record CategoryOption(UUID id, String nameEn, String nameHi,
                                 ExpenseCategoryKey key, boolean isActive) {
    }
}
