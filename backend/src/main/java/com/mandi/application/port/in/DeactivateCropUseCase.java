package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.CropCommand;
import com.mandi.application.port.in.dto.CropResult;

/** Hides one of the firm's own crops from new entries; history stays. Not while it is in stock. Owner only. */
public interface DeactivateCropUseCase {

    CropResult deactivate(CropCommand command);
}
