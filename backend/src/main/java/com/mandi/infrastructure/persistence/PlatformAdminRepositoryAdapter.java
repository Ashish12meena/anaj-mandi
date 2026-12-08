package com.mandi.infrastructure.persistence;

import org.springframework.stereotype.Component;

import com.mandi.application.port.out.PlatformAdminRepositoryPort;
import com.mandi.domain.entity.identity.PlatformAdmin;
import com.mandi.infrastructure.persistence.jpa.PlatformAdminCommandRepository;

@Component
class PlatformAdminRepositoryAdapter implements PlatformAdminRepositoryPort {

    private final PlatformAdminCommandRepository admins;

    PlatformAdminRepositoryAdapter(PlatformAdminCommandRepository admins) {
        this.admins = admins;
    }

    @Override
    public boolean isActiveAdmin(long userId) {
        return admins.isActiveAdmin(userId);
    }

    @Override
    public boolean anyExists() {
        return admins.count() > 0;
    }

    @Override
    public PlatformAdmin save(PlatformAdmin admin) {
        return admins.saveAndFlush(admin);
    }
}
