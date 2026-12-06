package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.FirmMandiResult;
import com.mandi.application.port.in.dto.UpdateFirmMandiOptionsCommand;

/** Weight used for the amount and the part-filled bag rule (owner only). */
public interface UpdateFirmMandiOptionsUseCase {

    FirmMandiResult updateOptions(UpdateFirmMandiOptionsCommand command);
}
