package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.CancelOwnerMoneyCommand;
import com.mandi.application.port.in.dto.OwnerMoneyResult;

/** Cancel an owner money entry with a reason: the account goes back (PRD 20.3). Owner only. */
public interface CancelOwnerMoneyUseCase {

    OwnerMoneyResult cancel(CancelOwnerMoneyCommand command);
}
