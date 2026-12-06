package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.CreateFirmCommand;
import com.mandi.application.port.in.dto.FirmCreatedResult;

/** Firm registration (PRD 4.2): the firm and everything it starts with (sql/v1 README 4). */
public interface CreateFirmUseCase {
    FirmCreatedResult create(CreateFirmCommand command);
}
