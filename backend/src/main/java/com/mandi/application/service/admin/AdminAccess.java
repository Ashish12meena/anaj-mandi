package com.mandi.application.service.admin;

import org.springframework.stereotype.Component;

import com.mandi.application.port.out.PlatformAdminRepositoryPort;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.MandiErrorCode;

/**
 * The one check every admin use case makes first (PRD 4.8). The admin session alone is not
 * enough: an administrator deactivated after logging in is refused on the next call.
 */
@Component
class AdminAccess {

    private final PlatformAdminRepositoryPort admins;

    AdminAccess(PlatformAdminRepositoryPort admins) {
        this.admins = admins;
    }

    /** NOT_PLATFORM_ADMIN unless the user is an active platform administrator. */
    void requireAdmin(Long userId) {
        if (userId == null || !admins.isActiveAdmin(userId)) {
            throw ApiException.of(MandiErrorCode.NOT_PLATFORM_ADMIN);
        }
    }
}
