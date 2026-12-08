package com.mandi.infrastructure.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import com.mandi.application.port.in.BootstrapPlatformAdminUseCase;
import com.mandi.application.port.in.dto.BootstrapAdminCommand;
import com.mandi.application.port.in.dto.BootstrapAdminResult;
import com.mandi.infrastructure.config.properties.AdminProperties;

/**
 * Makes the first platform administrator when the app starts (PRD 4.8): set
 * {@code ADMIN_BOOTSTRAP_MOBILE} to the mobile number of a registered user and restart. It does
 * nothing once any administrator exists, so the setting can stay; later administrators are added
 * from the admin area.
 *
 * <p>Never stops the app: a wrong or unregistered number is only written to the log.
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final BootstrapPlatformAdminUseCase bootstrap;
    private final AdminProperties properties;

    AdminBootstrap(BootstrapPlatformAdminUseCase bootstrap, AdminProperties properties) {
        this.bootstrap = bootstrap;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        BootstrapAdminResult result = bootstrap.bootstrap(new BootstrapAdminCommand(properties.bootstrapMobile()));
        switch (result.outcome()) {
            case OFF, ADMIN_EXISTS -> log.debug("Admin bootstrap: {}", result.outcome());
            case CREATED -> log.info("Admin bootstrap: the user with ADMIN_BOOTSTRAP_MOBILE is now the first platform administrator.");
            case INVALID_MOBILE -> log.warn("Admin bootstrap: ADMIN_BOOTSTRAP_MOBILE is not a valid 10-digit Indian mobile number.");
            case USER_NOT_REGISTERED -> log.warn("Admin bootstrap: no registered user has the ADMIN_BOOTSTRAP_MOBILE number yet. "
                    + "Register that number in the app, then restart.");
        }
    }
}
