package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.FirmMemberCommand;
import com.mandi.application.port.in.dto.FirmMemberResult;

/** Ends a member's access to the firm; their name stays on what they did. Owner only; not on yourself. */
public interface DeactivateMemberUseCase {

    FirmMemberResult deactivate(FirmMemberCommand command);
}
