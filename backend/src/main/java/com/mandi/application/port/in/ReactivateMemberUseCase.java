package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.FirmMemberCommand;
import com.mandi.application.port.in.dto.FirmMemberResult;

/** Gives a deactivated member their access back. Owner only. */
public interface ReactivateMemberUseCase {

    FirmMemberResult reactivate(FirmMemberCommand command);
}
