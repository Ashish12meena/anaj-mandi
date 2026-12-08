package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.SaveSystemCropCommand;
import com.mandi.application.port.in.dto.SystemCropResult;

/** Adds a system crop, seen by every firm (PRD 6). English and Hindi names are required. */
public interface CreateSystemCropUseCase {
    SystemCropResult create(SaveSystemCropCommand command);
}
