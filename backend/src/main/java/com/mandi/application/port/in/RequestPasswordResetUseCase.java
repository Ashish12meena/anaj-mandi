package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.OtpSentResult;
import com.mandi.application.port.in.dto.RequestPasswordResetCommand;

/** Forgotten password step 1: an OTP is sent to the registered mobile number (PRD 4.1). */
public interface RequestPasswordResetUseCase {
    OtpSentResult request(RequestPasswordResetCommand command);
}
