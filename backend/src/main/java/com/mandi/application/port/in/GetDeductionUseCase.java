package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.DeductionQuery;
import com.mandi.application.port.in.dto.DeductionResult;

/** One additional deduction. Each action needs its permission. */
public interface GetDeductionUseCase {

    DeductionResult get(DeductionQuery query);
}
