package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.ApproveDeductionCommand;
import com.mandi.application.port.in.dto.DeductionResult;

/** Approve a pending deduction, which posts it to the farmer's account (PRD 12.5, 12.6). Owner only. */
public interface ApproveDeductionUseCase {

    DeductionResult approve(ApproveDeductionCommand command);
}
