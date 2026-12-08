package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.SetSystemCropActiveCommand;
import com.mandi.application.port.in.dto.SystemCropResult;

/**
 * Deactivates or reactivates a system crop. Inactive: firms no longer see it for new entries;
 * what they already recorded keeps it.
 */
public interface SetSystemCropActiveUseCase {
    SystemCropResult setActive(SetSystemCropActiveCommand command);
}
