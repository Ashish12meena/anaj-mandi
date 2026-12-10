package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.DeductionResult;
import com.mandi.application.port.in.dto.RejectDeductionCommand;

/** Reject a pending deduction; nothing is posted (PRD 12.6). Owner only. */
public interface RejectDeductionUseCase {

    DeductionResult reject(RejectDeductionCommand command);
}
