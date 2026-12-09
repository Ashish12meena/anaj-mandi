package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.ExpenseResult;
import com.mandi.application.port.in.dto.CancelExpenseCommand;

/** Cancel an expense with a reason, and its payment (PRD 20.3); owner only. */
public interface CancelExpenseUseCase {

    ExpenseResult cancel(CancelExpenseCommand c);
}
