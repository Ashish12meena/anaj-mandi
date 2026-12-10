package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.DeductionResult;
import com.mandi.application.port.in.dto.RequestDeductionCommand;

/** Ask for an additional deduction from a farmer (PRD 12.4). Any member; it waits for the owner. */
public interface RequestDeductionUseCase {

    DeductionResult request(RequestDeductionCommand command);
}
