package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.CreateCropCommand;
import com.mandi.application.port.in.dto.CropResult;

/** Adds a firm crop, visible only to this firm (PRD 6). Owner only. */
public interface CreateCropUseCase {

    CropResult create(CreateCropCommand command);
}
