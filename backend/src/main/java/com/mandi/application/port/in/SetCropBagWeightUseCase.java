package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.CropResult;
import com.mandi.application.port.in.dto.SetCropBagWeightCommand;

/** Sets or clears the firm's default bag weight for any crop it can use (PRD 5.7 step 3). Owner only. */
public interface SetCropBagWeightUseCase {

    CropResult setBagWeight(SetCropBagWeightCommand command);
}
