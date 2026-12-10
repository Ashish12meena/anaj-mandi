package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.ExpenseCategoryKey;

/**
 * Active expenses in a period by category (PRD 19.5), largest first.
 *
 * @param fromBills the part that came from charges the firm pays on purchases and sales
 */
public record ExpensesByCategoryReportResult(LocalDate from, LocalDate to, List<Row> rows) {

    public record Row(UUID categoryId, String nameEn, String nameHi, ExpenseCategoryKey systemKey, long count, BigDecimal paid,
                      BigDecimal unpaid, BigDecimal fromBills) {
    }
}
