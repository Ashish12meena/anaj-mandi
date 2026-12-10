package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.ReportPeriodQuery;
import com.mandi.application.port.in.dto.ProfitReportResult;

/** Profit for a period, from the books (PRD 17.3). Any member of the firm (PRD 4.6). */
public interface GetProfitReportUseCase {

    ProfitReportResult profit(ReportPeriodQuery query);
}
