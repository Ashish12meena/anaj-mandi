package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.ResetPasswordCommand;

/** Forgotten password step 3: the new password is saved and every session of the user ends. */
public interface ResetPasswordUseCase {
    void reset(ResetPasswordCommand command);
}
