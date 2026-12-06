package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.PasswordResetTicketResult;
import com.mandi.application.port.in.dto.VerifyPasswordResetCommand;

/** Forgotten password step 2: the OTP is right; the user may now set a new password. */
public interface VerifyPasswordResetUseCase {
    PasswordResetTicketResult verify(VerifyPasswordResetCommand command);
}
