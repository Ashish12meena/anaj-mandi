package com.mandi.api.v1.report.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.MoneyAccountType;

/** The firm's position on a date (PRD 19.6), from the books. {@code assets - liabilities = ownerSide}. */
public record FinancialOverviewResponse(LocalDate asOf, LocalDate goLiveDate, List<Cash> cash, String cashTotal, String stockValue,
                                        String notReceivedValue, String clientReceivables, String farmerAdvances, String assets,
                                        String farmerPayables, String clientAdvances, String unpaidExpenses, String liabilities,
                                        String openingNet, String ownerAdded, String ownerWithdrawn, String profitToDate,
                                        String ownerSide) {

    public record Cash(UUID id, String name, MoneyAccountType type, String balance) {
    }
}
