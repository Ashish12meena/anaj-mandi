package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.CropCommand;
import com.mandi.application.port.in.dto.CropResult;

/** Brings one of the firm's own crops back. Owner only. */
public interface ReactivateCropUseCase {

    CropResult reactivate(CropCommand command);
}
