package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.GodownResult;
import com.mandi.application.port.in.dto.UpdateGodownCommand;

/** Renames a godown or changes its address. Owner only. */
public interface UpdateGodownUseCase {

    GodownResult update(UpdateGodownCommand command);
}
