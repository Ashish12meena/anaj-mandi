package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.AdminQuery;
import com.mandi.application.port.in.dto.AdminResult;

/** The administrator of this session, if still an active administrator (NOT_PLATFORM_ADMIN otherwise). */
public interface GetCurrentAdminUseCase {
    AdminResult get(AdminQuery query);
}
