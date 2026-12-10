package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.MoneyAccountType;

/**
 * The firm's position on a date (PRD 19.6), read from the balances of the books up to that date. Not a
 * balance sheet. {@code assets - liabilities} equals {@code ownerSide} because every entry balances.
 *
 * @param cash               each cash and bank account with a balance on the date
 * @param notReceivedValue   purchased, not yet received
 * @param farmerAdvances     farmers who owe the firm (paid ahead)
 * @param clientAdvances     clients the firm owes (paid ahead)
 * @param openingNet         the starting position from opening balances
 * @param ownerWithdrawn     positive: what the owner took out
 * @param profitToDate       income less expenses on every entry up to the date
 */
public record FinancialOverviewResult(LocalDate asOf, LocalDate goLiveDate, List<Cash> cash, BigDecimal cashTotal, BigDecimal stockValue,
                                      BigDecimal notReceivedValue, BigDecimal clientReceivables, BigDecimal farmerAdvances,
                                      BigDecimal assets, BigDecimal farmerPayables, BigDecimal clientAdvances,
                                      BigDecimal unpaidExpenses, BigDecimal liabilities, BigDecimal openingNet,
                                      BigDecimal ownerAdded, BigDecimal ownerWithdrawn, BigDecimal profitToDate,
                                      BigDecimal ownerSide) {

    public record Cash(UUID id, String name, MoneyAccountType type, BigDecimal balance) {
    }
}
