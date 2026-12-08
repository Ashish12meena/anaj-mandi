package com.mandi.application.port.in;

import java.util.List;

import com.mandi.application.port.in.dto.AdminMandiResult;
import com.mandi.application.port.in.dto.AdminQuery;

/** Every supported mandi, active or not, with its charge counts and the firms using it (PRD 4.8, 5.1). */
public interface ListAdminMandisUseCase {
    List<AdminMandiResult> list(AdminQuery query);
}
