package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.AdminMandiDetailResult;
import com.mandi.application.port.in.dto.RemoveStandardRuleCommand;

/** Admin: remove a standard charge, weight rule, rounding rule or bag weight; firms' copies end only if they apply the update. */
public interface RemoveStandardRuleUseCase {
    AdminMandiDetailResult removeRule(RemoveStandardRuleCommand command);
}
