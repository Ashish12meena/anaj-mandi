package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.AdminMandiDetailResult;
import com.mandi.application.port.in.dto.PublishStandardSettingsCommand;

/**
 * Admin: "Publish to firms" (PRD 5.1). A new version of the mandi's standard settings; firms that
 * use the mandi then see "Updated standard charges available". No firm changes by itself.
 */
public interface PublishStandardSettingsUseCase {
    AdminMandiDetailResult publish(PublishStandardSettingsCommand command);
}
