package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.OpeningBalancesQuery;
import com.mandi.application.port.in.dto.OpeningBalancesResult;

/** Every opening balance of the firm, with what the add form offers (PRD 16). Any member. */
public interface GetOpeningBalancesUseCase {

    OpeningBalancesResult get(OpeningBalancesQuery query);
}
