package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.FirmSettingsQuery;
import com.mandi.application.port.in.dto.FirmSettingsResult;

/** The active firm's profile and settings (PRD 4.2-4.3). Any member may read them. */
public interface GetFirmSettingsUseCase {

    FirmSettingsResult get(FirmSettingsQuery query);
}
