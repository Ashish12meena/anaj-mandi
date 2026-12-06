package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.GodownListResult;
import com.mandi.application.port.in.dto.GodownsQuery;

/** The active firm's godowns with the stock each holds (PRD 11.1). Any member. */
public interface ListGodownsUseCase {

    GodownListResult list(GodownsQuery query);
}
