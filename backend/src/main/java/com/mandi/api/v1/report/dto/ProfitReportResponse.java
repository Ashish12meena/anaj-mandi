package com.mandi.api.v1.report.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.ExpenseCategoryKey;

/** Profit for a period (PRD 17.3), from the books. Amounts as strings, e.g. "1250.00". */
public record ProfitReportResponse(LocalDate from, LocalDate to, String grossSales, String saleDeductions, String netSales,
                                   String costOfGoods, String farmerDeductions, String approvedDeductions, String expenses,
                                   String stockGain, String stockLoss, String otherIncome, String profit, long saleCount,
                                   List<Category> expensesByCategory) {

    public record Category(UUID id, String nameEn, String nameHi, ExpenseCategoryKey systemKey, String amount) {
    }
}
