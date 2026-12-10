package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.ReportPeriodQuery;
import com.mandi.application.port.in.dto.SaleMarginsReportResult;

/** Margin per confirmed sale in a period (PRD 19.4). Any member of the firm (PRD 4.6). */
public interface GetSaleMarginsReportUseCase {

    SaleMarginsReportResult saleMargins(ReportPeriodQuery query);
}
