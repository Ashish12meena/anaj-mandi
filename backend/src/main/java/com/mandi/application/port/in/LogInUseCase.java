package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.LogInCommand;
import com.mandi.application.port.in.dto.SignedInResult;

/** Login with mobile number + password (PRD 4.1), with the temporary block after repeated failures. */
public interface LogInUseCase {
    SignedInResult logIn(LogInCommand command);
}
