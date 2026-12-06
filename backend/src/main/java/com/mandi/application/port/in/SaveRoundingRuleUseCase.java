package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.MandiRulesResult;
import com.mandi.application.port.in.dto.SaveRoundingRuleCommand;

/** Add or change a rounding rule from a date (owner only). */
public interface SaveRoundingRuleUseCase {

    MandiRulesResult save(SaveRoundingRuleCommand command);
}
