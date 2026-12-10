package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.DashboardQuery;
import com.mandi.application.port.in.dto.DashboardResult;

/** Today's figures, each kept separate (PRD 19.1). Any member of the firm (PRD 4.6). */
public interface GetDashboardUseCase {

    DashboardResult get(DashboardQuery query);
}
