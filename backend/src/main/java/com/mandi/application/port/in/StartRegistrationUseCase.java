package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.OtpSentResult;
import com.mandi.application.port.in.dto.StartRegistrationCommand;

/** Registration step 1 (PRD 4.1): name, mobile, optional email, password; an OTP is sent. */
public interface StartRegistrationUseCase {
    OtpSentResult start(StartRegistrationCommand command);
}
