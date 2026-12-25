package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.ApplyFirmRoleCommand;
import com.mandi.application.port.in.dto.FirmRoleResult;

/** Copies a role's ticks onto the users who have it. Owner only. */
public interface ApplyFirmRoleUseCase {

    FirmRoleResult apply(ApplyFirmRoleCommand command);
}
