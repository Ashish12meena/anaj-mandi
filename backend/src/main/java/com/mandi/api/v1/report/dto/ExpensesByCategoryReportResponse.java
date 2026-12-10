package com.mandi.api.v1.report.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.ExpenseCategoryKey;

/** Active expenses in a period by category (PRD 19.5), largest first. */
public record ExpensesByCategoryReportResponse(LocalDate from, LocalDate to, List<Row> rows) {

    public record Row(UUID categoryId, String nameEn, String nameHi, ExpenseCategoryKey systemKey, long count, String paid,
                      String unpaid, String fromBills) {
    }
}
