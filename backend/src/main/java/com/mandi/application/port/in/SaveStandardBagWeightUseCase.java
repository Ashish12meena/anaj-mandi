package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.AdminMandiDetailResult;
import com.mandi.application.port.in.dto.SaveStandardBagWeightCommand;

/** Admin: add or change a standard bag weight, one per crop (PRD 5.1, 6). */
public interface SaveStandardBagWeightUseCase {
    AdminMandiDetailResult saveBagWeight(SaveStandardBagWeightCommand command);
}
