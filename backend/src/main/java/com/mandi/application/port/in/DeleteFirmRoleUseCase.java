package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.FirmRoleCommand;

/** Deletes a role; its users keep their ticks and show "No role". Owner only. */
public interface DeleteFirmRoleUseCase {

    void delete(FirmRoleCommand command);
}
