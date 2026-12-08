package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.AdminMandiDetailResult;
import com.mandi.application.port.in.dto.AdminMandiQuery;

/** One supported mandi with its current standard settings (PRD 5.1). */
public interface GetAdminMandiUseCase {
    AdminMandiDetailResult get(AdminMandiQuery query);
}
