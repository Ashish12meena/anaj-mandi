package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.CloseYearCommand;
import com.mandi.application.port.in.dto.LockStatusResult;

/** Close an ended financial year: the books lock up to its last day. Owner only (PRD 20.4). */
public interface CloseYearUseCase {

    LockStatusResult close(CloseYearCommand command);
}
