package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.DeductionListResult;
import com.mandi.application.port.in.dto.DeductionsQuery;

/** The register of additional deductions, filtered (PRD 12.4-12.6). Each action needs its permission. */
public interface ListDeductionsUseCase {

    DeductionListResult list(DeductionsQuery query);
}
