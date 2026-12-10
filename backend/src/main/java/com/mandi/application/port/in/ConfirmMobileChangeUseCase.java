package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.ConfirmMobileChangeCommand;
import com.mandi.application.port.in.dto.CurrentUserResult;

/** My account: the code sent to the new number makes it the user's sign-in number. */
public interface ConfirmMobileChangeUseCase {
    CurrentUserResult confirmMobileChange(ConfirmMobileChangeCommand command);
}
