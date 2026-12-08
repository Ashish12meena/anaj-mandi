package com.mandi.application.port.in;

import java.util.List;

import com.mandi.application.port.in.dto.AdminQuery;
import com.mandi.application.port.in.dto.SystemCropResult;

/** Every system crop, active or not (PRD 4.8, 6). Administrators only. */
public interface ListSystemCropsUseCase {
    List<SystemCropResult> list(AdminQuery query);
}
