package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.PartyQuery;
import com.mandi.application.port.in.dto.PartyResult;

/** One farmer (or client) with balance and last activity (PRD 7.4). Each action needs its permission. */
public interface GetPartyUseCase {

    PartyResult get(PartyQuery query);
}
