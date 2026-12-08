package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.BootstrapAdminCommand;
import com.mandi.application.port.in.dto.BootstrapAdminResult;

/**
 * Makes the first platform administrator at start-up (env {@code ADMIN_BOOTSTRAP_MOBILE}): only
 * while no administrator exists, and only for a registered user. Running it again changes nothing.
 */
public interface BootstrapPlatformAdminUseCase {
    BootstrapAdminResult bootstrap(BootstrapAdminCommand command);
}
