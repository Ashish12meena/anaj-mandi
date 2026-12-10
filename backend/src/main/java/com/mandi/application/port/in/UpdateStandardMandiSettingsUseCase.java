package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.AdminMandiDetailResult;
import com.mandi.application.port.in.dto.UpdateStandardMandiSettingsCommand;

/** Admin: the mandi's amount weight basis and part-filled bag rule, copied to firms that add the mandi. */
public interface UpdateStandardMandiSettingsUseCase {
    AdminMandiDetailResult updateMandiSettings(UpdateStandardMandiSettingsCommand command);
}
