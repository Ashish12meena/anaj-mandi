package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.AddFirmMandiCommand;
import com.mandi.application.port.in.dto.FirmMandiResult;

/** Add a supported mandi with a copy of its standard settings from today (owner only). */
public interface AddFirmMandiUseCase {

    FirmMandiResult add(AddFirmMandiCommand command);
}
