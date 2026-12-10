package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.OtpSentResult;
import com.mandi.application.port.in.dto.StartMobileChangeCommand;

/** My account: checks the password and sends a code to the new mobile number. */
public interface StartMobileChangeUseCase {
    OtpSentResult startMobileChange(StartMobileChangeCommand command);
}
