package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.GodownCommand;
import com.mandi.application.port.in.dto.GodownResult;

/**
 * Stops a godown being offered for new entries; its history stays. Owner only. Refused for the
 * default godown and for a godown that still holds stock.
 */
public interface DeactivateGodownUseCase {

    GodownResult deactivate(GodownCommand command);
}
