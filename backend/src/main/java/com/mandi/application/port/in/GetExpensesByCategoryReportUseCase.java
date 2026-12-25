package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.ReportPeriodQuery;
import com.mandi.application.port.in.dto.ExpensesByCategoryReportResult;

/** Expenses in a period by category, paid and unpaid (PRD 19.5). Each action needs its permission. */
public interface GetExpensesByCategoryReportUseCase {

    ExpensesByCategoryReportResult expensesByCategory(ReportPeriodQuery query);
}
