package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.AddMoneyAccountCommand;
import com.mandi.application.port.in.dto.MoneyAccountResult;

/** Add a cash or bank account, with its own ledger account. Owner only. */
public interface AddMoneyAccountUseCase {

    MoneyAccountResult add(AddMoneyAccountCommand command);
}
