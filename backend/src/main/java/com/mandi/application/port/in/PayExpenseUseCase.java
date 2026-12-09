package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.ExpenseResult;
import com.mandi.application.port.in.dto.PayExpenseCommand;

/** Record the payment of an unpaid expense (PRD 15.3); any member. */
public interface PayExpenseUseCase {

    ExpenseResult pay(PayExpenseCommand c);
}
