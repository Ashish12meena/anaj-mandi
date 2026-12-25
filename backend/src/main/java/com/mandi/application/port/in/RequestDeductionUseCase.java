package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.DeductionResult;
import com.mandi.application.port.in.dto.RequestDeductionCommand;

/** Ask for an additional deduction from a farmer (PRD 12.4). Each action needs its permission. */
public interface RequestDeductionUseCase {

    DeductionResult request(RequestDeductionCommand command);
}
