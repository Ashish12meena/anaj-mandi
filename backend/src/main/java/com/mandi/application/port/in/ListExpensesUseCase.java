package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.ExpenseListResult;
import com.mandi.application.port.in.dto.ExpensesQuery;

/** One page of the firm's expenses, newest first, filtered, with the totals of all that match (PRD 15, 19.5). */
public interface ListExpensesUseCase {

    ExpenseListResult list(ExpensesQuery q);
}
