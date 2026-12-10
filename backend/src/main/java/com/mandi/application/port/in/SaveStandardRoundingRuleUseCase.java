package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.AdminMandiDetailResult;
import com.mandi.application.port.in.dto.SaveStandardRoundingRuleCommand;

/** Admin: add or change a standard rounding rule, one per target (PRD 5.1, 5.6). */
public interface SaveStandardRoundingRuleUseCase {
    AdminMandiDetailResult saveRoundingRule(SaveStandardRoundingRuleCommand command);
}
