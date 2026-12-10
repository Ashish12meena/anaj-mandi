package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.FinancialOverviewQuery;
import com.mandi.application.port.in.dto.FinancialOverviewResult;

/** The firm's position on a date, from the books (PRD 19.6). Any member of the firm (PRD 4.6). */
public interface GetFinancialOverviewUseCase {

    FinancialOverviewResult get(FinancialOverviewQuery query);
}
