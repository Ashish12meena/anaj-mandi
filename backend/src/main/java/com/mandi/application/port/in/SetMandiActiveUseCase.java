package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.AdminMandiResult;
import com.mandi.application.port.in.dto.SetMandiActiveCommand;

/**
 * Deactivates or reactivates a supported mandi (PRD 5.1). Inactive: new firms cannot choose it;
 * firms that have it keep using it. The app default cannot be deactivated (MANDI_IS_APP_DEFAULT).
 */
public interface SetMandiActiveUseCase {
    AdminMandiResult setActive(SetMandiActiveCommand command);
}
