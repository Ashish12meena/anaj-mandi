package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.CancelOpeningBalanceCommand;
import com.mandi.application.port.in.dto.OpeningBalanceResult;

/** Cancel a wrong opening balance: its postings are reversed. Owner only (PRD 16.3). */
public interface CancelOpeningBalanceUseCase {

    OpeningBalanceResult cancel(CancelOpeningBalanceCommand command);
}
