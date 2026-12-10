package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.CancelDeductionCommand;
import com.mandi.application.port.in.dto.DeductionResult;

/** Cancel an approved deduction, reversing its posting (PRD 12.6, 20.3). Owner only. */
public interface CancelDeductionUseCase {

    DeductionResult cancel(CancelDeductionCommand command);
}
