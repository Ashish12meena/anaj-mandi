package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.FirmSettingsResult;
import com.mandi.application.port.in.dto.UpdateFirmProfileCommand;

/** Changes the firm's name, contact and address details (PRD 4.2). Owner only. */
public interface UpdateFirmProfileUseCase {

    FirmSettingsResult update(UpdateFirmProfileCommand command);
}
