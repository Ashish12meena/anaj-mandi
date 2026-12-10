package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.ExpenseCategoryKey;

/**
 * Profit for a period (PRD 17.3), read from the income and expense accounts of the books, so it
 * always agrees with them: profit = net sales - cost of goods + deductions recovered from farmers +
 * approved additional deductions - expenses + stock gains - stock losses + other income.
 *
 * @param expensesByCategory the expenses line by category, largest first
 * @param saleCount          confirmed sales dated in the period
 */
public record ProfitReportResult(LocalDate from, LocalDate to, BigDecimal grossSales, BigDecimal saleDeductions,
                                 BigDecimal netSales, BigDecimal costOfGoods, BigDecimal farmerDeductions,
                                 BigDecimal approvedDeductions, BigDecimal expenses, BigDecimal stockGain, BigDecimal stockLoss,
                                 BigDecimal otherIncome, BigDecimal profit, long saleCount,
                                 List<CategoryAmount> expensesByCategory) {

    /** {@code id} null for an expense account with no category. */
    public record CategoryAmount(UUID id, String nameEn, String nameHi, ExpenseCategoryKey systemKey, BigDecimal amount) {
    }
}
