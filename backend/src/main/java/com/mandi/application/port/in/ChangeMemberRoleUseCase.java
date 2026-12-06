package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.ChangeMemberRoleCommand;
import com.mandi.application.port.in.dto.FirmMemberResult;

/** Makes a member an owner or staff. Owner only; not on yourself. */
public interface ChangeMemberRoleUseCase {

    FirmMemberResult changeRole(ChangeMemberRoleCommand command);
}
