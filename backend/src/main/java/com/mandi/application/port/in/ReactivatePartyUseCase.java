package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.PartyCommand;
import com.mandi.application.port.in.dto.PartyResult;

/** Brings a deactivated farmer or client back into selection lists (PRD 7.5). Owner or staff. */
public interface ReactivatePartyUseCase {

    PartyResult reactivate(PartyCommand command);
}
