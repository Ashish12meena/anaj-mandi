package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.CurrentUserQuery;
import com.mandi.application.port.in.dto.CurrentUserResult;

/** The logged-in user, the firms they can open and the active one. */
public interface GetCurrentUserUseCase {
    CurrentUserResult get(CurrentUserQuery query);
}
