package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.CropResult;
import com.mandi.application.port.in.dto.UpdateCropCommand;

/** Renames one of the firm's own crops (system crop names are the platform's). Owner only. */
public interface UpdateCropUseCase {

    CropResult update(UpdateCropCommand command);
}
