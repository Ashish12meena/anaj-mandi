package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.PartiesQuery;
import com.mandi.application.port.in.dto.PartyListResult;

/** Every farmer (or client) of the firm, active or not, with balance and last activity (PRD 7, 12.1). Any member. */
public interface ListPartiesUseCase {

    PartyListResult list(PartiesQuery query);
}
