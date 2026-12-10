package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.ChargesReportQuery;
import com.mandi.application.port.in.dto.ChargesReportResult;

/** Purchase or sale charges in a period by charge and treatment (PRD 19.2, 19.4). Any member of the firm (PRD 4.6). */
public interface GetChargesReportUseCase {

    ChargesReportResult charges(ChargesReportQuery query);
}
