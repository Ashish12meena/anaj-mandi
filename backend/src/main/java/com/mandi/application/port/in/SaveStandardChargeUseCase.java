package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.AdminMandiDetailResult;
import com.mandi.application.port.in.dto.SaveStandardChargeCommand;

/** Admin: add or change a standard charge of a supported mandi (PRD 5.1, 5.4). Firms see it only once published. */
public interface SaveStandardChargeUseCase {
    AdminMandiDetailResult saveCharge(SaveStandardChargeCommand command);
}
