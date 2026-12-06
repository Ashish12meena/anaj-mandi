package com.mandi.infrastructure.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.application.port.out.UserFirmView;
import com.mandi.domain.entity.firm.DocumentSequence;
import com.mandi.domain.entity.firm.Firm;
import com.mandi.domain.entity.identity.FirmMembership;
import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.MembershipStatus;
import com.mandi.infrastructure.persistence.jpa.DocumentSequenceQueryRepository;
import com.mandi.infrastructure.persistence.jpa.FirmCommandRepository;
import com.mandi.infrastructure.persistence.jpa.FirmMembershipCommandRepository;
import com.mandi.infrastructure.persistence.jpa.FirmMembershipQueryRepository;

@Component
class FirmRepositoryAdapter implements FirmRepositoryPort {

    private final FirmCommandRepository firms;
    private final FirmMembershipCommandRepository memberships;
    private final FirmMembershipQueryRepository membershipQuery;
    private final DocumentSequenceQueryRepository sequenceQuery;

    FirmRepositoryAdapter(FirmCommandRepository firms, FirmMembershipCommandRepository memberships,
                          FirmMembershipQueryRepository membershipQuery, DocumentSequenceQueryRepository sequenceQuery) {
        this.firms = firms;
        this.memberships = memberships;
        this.membershipQuery = membershipQuery;
        this.sequenceQuery = sequenceQuery;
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

    @Override
    public Optional<Firm> findFirm(long firmId) {
        return firms.findById(firmId);
    }

    @Override
    public Optional<MembershipRole> findActiveRole(long firmId, long userId) {
        return membershipQuery.findRole(firmId, userId, MembershipStatus.ACTIVE);
    }

    @Override
    public List<DocumentSequence> findDocumentSequences(long firmId, String financialYear) {
        return sequenceQuery.findForYear(firmId, financialYear);
    }
}
