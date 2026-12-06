package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.MandiRulesResult;
import com.mandi.application.port.in.dto.SetMandiBagWeightCommand;

/** Set or end a crop's firm + mandi bag weight from a date (owner only). */
public interface SetMandiBagWeightUseCase {

    MandiRulesResult setBagWeight(SetMandiBagWeightCommand command);
}
