package com.mandi.application.port.out;

import com.mandi.domain.entity.identity.PlatformAdmin;

/** Platform administrators (db/migration/V1_01__identity.sql, platform_admins; PRD 4.8). */
public interface PlatformAdminRepositoryPort {

    /** The user is an administrator and not deactivated. */
    boolean isActiveAdmin(long userId);

    /** At least one administrator row exists, active or not. */
    boolean anyExists();

    PlatformAdmin save(PlatformAdmin admin);
}
