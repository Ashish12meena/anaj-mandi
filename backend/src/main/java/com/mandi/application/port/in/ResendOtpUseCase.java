package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.OtpSentResult;
import com.mandi.application.port.in.dto.ResendOtpCommand;

/** "Send the code again" during registration or password reset (30 s gap, 5 per hour). */
public interface ResendOtpUseCase {
    OtpSentResult resend(ResendOtpCommand command);
}
