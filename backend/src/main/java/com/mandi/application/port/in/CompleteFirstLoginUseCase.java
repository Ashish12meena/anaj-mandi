package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.CompleteFirstLoginCommand;
import com.mandi.application.port.in.dto.SignedInResult;

/** Checks the first-login code and sets the person's own password; they are logged in. */
public interface CompleteFirstLoginUseCase {

    SignedInResult complete(CompleteFirstLoginCommand command);
}
