package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.GodownCommand;
import com.mandi.application.port.in.dto.GodownResult;

/** Makes an active godown the firm's default (PRD 4.3). Owner only. */
public interface SetDefaultGodownUseCase {

    GodownResult setDefault(GodownCommand command);
}
