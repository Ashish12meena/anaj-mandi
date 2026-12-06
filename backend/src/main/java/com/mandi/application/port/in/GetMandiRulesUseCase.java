package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.MandiRulesQuery;
import com.mandi.application.port.in.dto.MandiRulesResult;

/** Every rule of a firm mandi (any member). */
public interface GetMandiRulesUseCase {

    MandiRulesResult get(MandiRulesQuery query);
}
