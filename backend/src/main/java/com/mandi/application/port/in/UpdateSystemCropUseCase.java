package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.SaveSystemCropCommand;
import com.mandi.application.port.in.dto.SystemCropResult;

/** Renames a system crop (English and Hindi names); every firm sees the new names. */
public interface UpdateSystemCropUseCase {
    SystemCropResult update(SaveSystemCropCommand command);
}
