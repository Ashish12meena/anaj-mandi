package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.MandiRulesResult;
import com.mandi.application.port.in.dto.SaveWeightRuleCommand;

/** Add or change a weight deduction from a date. */
public interface SaveWeightRuleUseCase {

    MandiRulesResult save(SaveWeightRuleCommand command);
}
