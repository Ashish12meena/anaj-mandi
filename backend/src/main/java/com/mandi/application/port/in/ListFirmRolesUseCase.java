package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.FirmRoleListResult;
import com.mandi.application.port.in.dto.FirmRolesQuery;

/** The firm's roles with their ticks (Settings -> Roles). Owner only. */
public interface ListFirmRolesUseCase {

    FirmRoleListResult list(FirmRolesQuery query);
}
