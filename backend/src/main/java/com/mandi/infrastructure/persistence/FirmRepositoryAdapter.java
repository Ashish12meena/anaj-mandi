package com.mandi.infrastructure.persistence;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.application.port.out.UserFirmView;
import com.mandi.domain.entity.firm.DocumentSequence;
import com.mandi.domain.entity.firm.Firm;
import com.mandi.domain.entity.firm.FirmRole;
import com.mandi.domain.entity.identity.FirmMembership;
import com.mandi.domain.enums.DocumentType;
import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.MembershipStatus;
import com.mandi.domain.enums.Permission;
import com.mandi.infrastructure.persistence.jpa.DocumentSequenceCommandRepository;
import com.mandi.infrastructure.persistence.jpa.DocumentSequenceQueryRepository;
import com.mandi.infrastructure.persistence.jpa.FirmCommandRepository;
import com.mandi.infrastructure.persistence.jpa.FirmMembershipCommandRepository;
import com.mandi.infrastructure.persistence.jpa.FirmMembershipQueryRepository;
import com.mandi.infrastructure.persistence.jpa.FirmQueryRepository;
import com.mandi.infrastructure.persistence.jpa.FirmRoleCommandRepository;

@Component
class FirmRepositoryAdapter implements FirmRepositoryPort {

    private final FirmCommandRepository firms;
    private final FirmMembershipCommandRepository memberships;
    private final FirmMembershipQueryRepository membershipQuery;
    private final DocumentSequenceQueryRepository sequenceQuery;
    private final DocumentSequenceCommandRepository sequences;
    private final FirmQueryRepository firmQuery;
    private final FirmRoleCommandRepository roles;

    FirmRepositoryAdapter(FirmCommandRepository firms, FirmMembershipCommandRepository memberships,
                          FirmMembershipQueryRepository membershipQuery, DocumentSequenceQueryRepository sequenceQuery,
                          DocumentSequenceCommandRepository sequences, FirmQueryRepository firmQuery,
                          FirmRoleCommandRepository roles) {
        this.firms = firms;
        this.roles = roles;
        this.sequences = sequences;
        this.firmQuery = firmQuery;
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
    public FirmRole saveRole(FirmRole role) {
        Objects.requireNonNull(role.getFirmId(), "firmId");
        return roles.save(role);
    }

    @Override
    public List<FirmRole> findRoles(long firmId) {
        return roles.findByFirmIdOrderByIdAsc(firmId);
    }

    @Override
    public Optional<FirmRole> findRole(long firmId, UUID rolePublicId) {
        return roles.findByFirmIdAndPublicId(firmId, Objects.requireNonNull(rolePublicId, "rolePublicId"));
    }

    @Override
    public void deleteRole(FirmRole role) {
        roles.delete(role);
    }

    @Override
    public Optional<FirmRole> findStarterRole(long firmId, String starterKey) {
        return roles.findByFirmIdAndStarterKey(firmId, Objects.requireNonNull(starterKey, "starterKey"));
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
    public Optional<Firm> lockFirm(long firmId) {
        return firmQuery.lockById(firmId);
    }

    @Override
    public List<FirmMembership> findMemberships(long firmId) {
        return membershipQuery.findByFirmIdOrderByIdAsc(firmId);
    }

    @Override
    public Optional<FirmMembership> findMembership(long firmId, UUID membershipPublicId) {
        return membershipQuery.findByFirmIdAndPublicId(firmId, Objects.requireNonNull(membershipPublicId, "membershipPublicId"));
    }

    @Override
    public Optional<FirmMembership> findMembershipOf(long firmId, long userId) {
        return membershipQuery.findByFirmIdAndUserId(firmId, userId);
    }

    @Override
    public boolean hasInvite(long userId) {
        return membershipQuery.hasStatus(userId, MembershipStatus.INVITED);
    }

    @Override
    public void acceptInvites(long userId, Instant at) {
        memberships.changeStatus(userId, MembershipStatus.INVITED, MembershipStatus.ACTIVE, at);
    }

    @Override
    public Optional<MembershipRole> findActiveRole(long firmId, long userId) {
        return membershipQuery.findRole(firmId, userId, MembershipStatus.ACTIVE);
    }

    @Override
    public Set<Permission> findPermissions(long firmId, long userId) {
        List<Permission> ticks = membershipQuery.findPermissions(firmId, userId);
        return ticks.isEmpty() ? EnumSet.noneOf(Permission.class) : EnumSet.copyOf(ticks);
    }

    @Override
    public List<DocumentSequence> findDocumentSequences(long firmId, String financialYear) {
        return sequenceQuery.findForYear(firmId, financialYear);
    }

    @Override
    public DocumentSequence lockDocumentSequence(long firmId, DocumentType type, String financialYear, String defaultPrefix) {
        String docType = type.name().toLowerCase(java.util.Locale.ROOT);
        sequences.ensureRow(firmId, docType, financialYear, defaultPrefix);
        return sequences.lock(firmId, type, financialYear).orElseThrow();
    }

    @Override
    public DocumentSequence saveDocumentSequence(DocumentSequence sequence) {
        Objects.requireNonNull(sequence.getFirmId(), "firmId");
        return sequences.saveAndFlush(sequence);
    }
}
