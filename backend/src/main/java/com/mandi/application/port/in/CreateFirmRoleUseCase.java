package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.FirmRoleResult;
import com.mandi.application.port.in.dto.SaveFirmRoleCommand;

/** Adds a role. Owner only. */
public interface CreateFirmRoleUseCase {

    FirmRoleResult create(SaveFirmRoleCommand command);
}
