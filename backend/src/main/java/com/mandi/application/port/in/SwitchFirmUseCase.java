package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.ActiveFirmResult;
import com.mandi.application.port.in.dto.SwitchFirmCommand;

/** Switching firm is an explicit action (PRD 4.5): only to a firm the user is an active member of. */
public interface SwitchFirmUseCase {
    ActiveFirmResult switchTo(SwitchFirmCommand command);
}
