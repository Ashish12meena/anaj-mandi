package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.PartyCommand;
import com.mandi.application.port.in.dto.PartyResult;

/**
 * Hides a farmer or client from selection lists, keeping its history (PRD 7.5). Owner or staff.
 * Refused while it has a balance (PARTY_HAS_BALANCE), so money owed either way is never hidden.
 */
public interface DeactivatePartyUseCase {

    PartyResult deactivate(PartyCommand command);
}
