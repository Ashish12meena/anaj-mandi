package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.FirmRoleResult;
import com.mandi.application.port.in.dto.SaveFirmRoleCommand;

/** Renames a role and replaces its ticks; its users keep theirs. Owner only. */
public interface UpdateFirmRoleUseCase {

    FirmRoleResult update(SaveFirmRoleCommand command);
}
