package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.GodownCommand;
import com.mandi.application.port.in.dto.GodownResult;

/** Brings a deactivated godown back. Owner only. */
public interface ReactivateGodownUseCase {

    GodownResult reactivate(GodownCommand command);
}
