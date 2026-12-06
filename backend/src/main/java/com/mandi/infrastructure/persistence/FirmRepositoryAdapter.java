package com.mandi.infrastructure.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.application.port.out.UserFirmView;
import com.mandi.domain.entity.firm.Firm;
import com.mandi.domain.entity.firm.Godown;
import com.mandi.domain.entity.identity.FirmMembership;
import com.mandi.domain.enums.MembershipStatus;
import com.mandi.infrastructure.persistence.jpa.FirmCommandRepository;
import com.mandi.infrastructure.persistence.jpa.FirmMembershipCommandRepository;
import com.mandi.infrastructure.persistence.jpa.FirmMembershipQueryRepository;
import com.mandi.infrastructure.persistence.jpa.GodownCommandRepository;

@Component
class FirmRepositoryAdapter implements FirmRepositoryPort {

    private final FirmCommandRepository firms;
    private final FirmMembershipCommandRepository memberships;
    private final FirmMembershipQueryRepository membershipQuery;
    private final GodownCommandRepository godowns;

    FirmRepositoryAdapter(FirmCommandRepository firms, FirmMembershipCommandRepository memberships,
                          FirmMembershipQueryRepository membershipQuery, GodownCommandRepository godowns) {
        this.firms = firms;
        this.memberships = memberships;
        this.membershipQuery = membershipQuery;
        this.godowns = godowns;
    }

    @Override
    public Firm saveFirm(Firm firm) {
        return firms.save(firm);
    }

    @Override
    public FirmMembership saveMembership(FirmMembership membership) {
        Objects.requireNonNull(membership.getFirmId(), "firmId");
        return memberships.save(membership);
    }

    @Override
    public Godown saveGodown(Godown godown) {
        Objects.requireNonNull(godown.getFirmId(), "firmId");
        return godowns.save(godown);
    }

    @Override
    public List<UserFirmView> findOpenableFirms(long userId) {
        return membershipQuery.findOpenable(userId, MembershipStatus.ACTIVE);
    }

    @Override
    public Optional<UserFirmView> findOpenableFirm(long userId, UUID firmPublicId) {
        return membershipQuery.findOpenable(userId, Objects.requireNonNull(firmPublicId, "firmPublicId"),
                MembershipStatus.ACTIVE);
    }

    @Override
    public void touchMembership(long firmId, long userId, Instant at) {
        memberships.touch(firmId, userId, at);
    }
}
