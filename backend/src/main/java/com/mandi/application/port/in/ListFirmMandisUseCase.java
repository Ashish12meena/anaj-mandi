package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.FirmMandiListResult;
import com.mandi.application.port.in.dto.FirmMandisQuery;

/** The firm's mandis and the ones it can add (any member). */
public interface ListFirmMandisUseCase {

    FirmMandiListResult list(FirmMandisQuery query);
}
