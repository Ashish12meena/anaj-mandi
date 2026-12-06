package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.AddOpeningBalanceCommand;
import com.mandi.application.port.in.dto.OpeningBalanceResult;

/** Enter an opening balance, dated on the go-live date, and post it. Owner only (PRD 16.3). */
public interface AddOpeningBalanceUseCase {

    OpeningBalanceResult add(AddOpeningBalanceCommand command);
}
