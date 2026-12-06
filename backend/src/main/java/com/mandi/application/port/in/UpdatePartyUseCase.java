package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.PartyResult;
import com.mandi.application.port.in.dto.UpdatePartyCommand;

/** Changes a farmer's or client's details (PRD 7). Owner or staff. Past bills keep the details they printed. */
public interface UpdatePartyUseCase {

    PartyResult update(UpdatePartyCommand command);
}
