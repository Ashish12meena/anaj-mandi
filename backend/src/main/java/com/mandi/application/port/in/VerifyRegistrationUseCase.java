package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.SignedInResult;
import com.mandi.application.port.in.dto.VerifyRegistrationCommand;

/** Registration step 2: the OTP is right, the account becomes active and the user is logged in. */
public interface VerifyRegistrationUseCase {
    SignedInResult verify(VerifyRegistrationCommand command);
}
