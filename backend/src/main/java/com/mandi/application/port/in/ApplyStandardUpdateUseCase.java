package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.ApplyStandardUpdateCommand;
import com.mandi.application.port.in.dto.MandiRulesResult;

/** Apply the standard settings update from a date (owner only). */
public interface ApplyStandardUpdateUseCase {

    MandiRulesResult apply(ApplyStandardUpdateCommand command);
}
