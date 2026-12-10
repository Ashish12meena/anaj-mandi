package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.AdminMandiDetailResult;
import com.mandi.application.port.in.dto.SaveStandardWeightRuleCommand;

/** Admin: add or change a standard weight deduction rule (PRD 5.1, 5.5). */
public interface SaveStandardWeightRuleUseCase {
    AdminMandiDetailResult saveWeightRule(SaveStandardWeightRuleCommand command);
}
