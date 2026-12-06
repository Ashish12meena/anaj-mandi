package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.FirmMandiCommand;
import com.mandi.application.port.in.dto.FirmMandiResult;

/** Make a mandi the firm's default (owner only). */
public interface SetDefaultFirmMandiUseCase {

    FirmMandiResult setDefault(FirmMandiCommand command);
}
