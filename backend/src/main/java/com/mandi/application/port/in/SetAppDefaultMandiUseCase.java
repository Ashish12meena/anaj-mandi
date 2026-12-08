package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.AdminMandiResult;
import com.mandi.application.port.in.dto.SetAppDefaultMandiCommand;

/**
 * Chooses the app default mandi (PRD 5.1): the one a new firm gets when it skips choosing. It
 * must be active (MANDI_INACTIVE) and have standard charges (MANDI_NOT_SET_UP). Exactly one.
 */
public interface SetAppDefaultMandiUseCase {
    AdminMandiResult setAppDefault(SetAppDefaultMandiCommand command);
}
