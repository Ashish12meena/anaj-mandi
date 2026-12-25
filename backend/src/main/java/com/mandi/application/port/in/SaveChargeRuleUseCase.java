package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.MandiRulesResult;
import com.mandi.application.port.in.dto.SaveChargeRuleCommand;

/** Add or change a charge from a date. */
public interface SaveChargeRuleUseCase {

    MandiRulesResult save(SaveChargeRuleCommand command);
}
