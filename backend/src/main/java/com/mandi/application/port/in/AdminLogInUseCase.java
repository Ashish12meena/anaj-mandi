package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.AdminResult;
import com.mandi.application.port.in.dto.LogInCommand;

/**
 * Platform administrator log in (PRD 4.8): the same mobile number and password as the user's
 * account, with the same block after repeated failures, and the account must be an active
 * administrator (NOT_PLATFORM_ADMIN otherwise).
 */
public interface AdminLogInUseCase {
    AdminResult logIn(LogInCommand command);
}
