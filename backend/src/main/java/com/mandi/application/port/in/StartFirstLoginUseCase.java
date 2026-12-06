package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.OtpSentResult;
import com.mandi.application.port.in.dto.StartFirstLoginCommand;

/** A person a firm has added (no account yet): sends a code to their mobile number. */
public interface StartFirstLoginUseCase {

    OtpSentResult start(StartFirstLoginCommand command);
}
