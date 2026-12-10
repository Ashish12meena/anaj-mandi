package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.CurrentUserResult;
import com.mandi.application.port.in.dto.UpdateMyProfileCommand;

/** My account: the signed-in user's own name and contact details (docs/plan.md, My account page). */
public interface UpdateMyProfileUseCase {
    CurrentUserResult updateProfile(UpdateMyProfileCommand command);
}
