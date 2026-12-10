package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.CancelMoneyTransferCommand;
import com.mandi.application.port.in.dto.MoneyTransferResult;

/** Cancel a transfer with a reason: both accounts go back (PRD 20.3). Owner only. */
public interface CancelMoneyTransferUseCase {

    MoneyTransferResult cancel(CancelMoneyTransferCommand command);
}
