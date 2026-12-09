package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.ExpenseResult;
import com.mandi.application.port.in.dto.RecordExpenseCommand;

/** Record an expense, paid now or unpaid (PRD 15.1); any member. */
public interface RecordExpenseUseCase {

    ExpenseResult record(RecordExpenseCommand c);
}
