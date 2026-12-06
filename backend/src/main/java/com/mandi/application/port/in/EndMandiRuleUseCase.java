package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.EndMandiRuleCommand;
import com.mandi.application.port.in.dto.MandiRulesResult;

/** Stop a rule from a date (owner only). */
public interface EndMandiRuleUseCase {

    MandiRulesResult end(EndMandiRuleCommand command);
}
