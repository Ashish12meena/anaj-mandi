package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.ChangeMyPasswordCommand;

/** My account: a new password, given the current one; the user's other sessions end. */
public interface ChangeMyPasswordUseCase {
    void changePassword(ChangeMyPasswordCommand command);
}
