package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.FirmMemberListResult;
import com.mandi.application.port.in.dto.FirmMembersQuery;

/** Everyone with access to the firm, with role and status (Settings -> Users). Owner only. */
public interface ListFirmMembersUseCase {

    FirmMemberListResult list(FirmMembersQuery query);
}
