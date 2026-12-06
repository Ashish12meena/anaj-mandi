package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.CreatePartyCommand;
import com.mandi.application.port.in.dto.PartyResult;

/** Adds a farmer or client (PRD 7.1, 7.2). Owner or staff. A shared mobile number is allowed (PRD 7.3). */
public interface CreatePartyUseCase {

    PartyResult create(CreatePartyCommand command);
}
