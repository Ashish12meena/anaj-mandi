package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.FirmSettingsResult;
import com.mandi.application.port.in.dto.UpdateFirmPreferencesCommand;

/** Changes stock receipt mode, default godown, default mandi and bill language (PRD 4.3). Owner only. */
public interface UpdateFirmPreferencesUseCase {

    FirmSettingsResult update(UpdateFirmPreferencesCommand command);
}
