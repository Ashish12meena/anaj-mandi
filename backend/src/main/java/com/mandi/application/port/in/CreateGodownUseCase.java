package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.CreateGodownCommand;
import com.mandi.application.port.in.dto.GodownResult;

/** Adds a godown (PRD 11.1). Owner only; names are unique in the firm, ignoring case. */
public interface CreateGodownUseCase {

    GodownResult create(CreateGodownCommand command);
}
