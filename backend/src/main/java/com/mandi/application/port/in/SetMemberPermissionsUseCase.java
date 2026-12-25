package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.FirmMemberResult;
import com.mandi.application.port.in.dto.SetMemberPermissionsCommand;

/** Saves a staff member's role and ticks (docs/permissions-plan.md). Owner only; not for owners or yourself. */
public interface SetMemberPermissionsUseCase {

    FirmMemberResult setPermissions(SetMemberPermissionsCommand command);
}
