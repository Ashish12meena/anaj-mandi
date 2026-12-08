package com.mandi.application.port.out;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mandi.domain.entity.firm.DocumentSequence;
import com.mandi.domain.entity.firm.Firm;
import com.mandi.domain.entity.identity.FirmMembership;
import com.mandi.domain.enums.DocumentType;
import com.mandi.domain.enums.MembershipRole;

/** Firms, memberships and document numbering (sql/v1/02_firm.sql). Godowns: GodownRepositoryPort. */
public interface FirmRepositoryPort {

    Firm saveFirm(Firm firm);

    FirmMembership saveMembership(FirmMembership membership);

    /** The firms this user can open, most recently used first. */
    List<UserFirmView> findOpenableFirms(long userId);

    /** One firm this user can open, by its public id; empty if not a member (or not active). */
    Optional<UserFirmView> findOpenableFirm(long userId, UUID firmPublicId);

    /** Records that the user is working in the firm (Settings -> Users, "last active"). */
    void touchMembership(long firmId, long userId, Instant at);

    Optional<Firm> findFirm(long firmId);

    /** The firm row, locked to the end of the transaction: membership changes are made one at a time. */
    Optional<Firm> lockFirm(long firmId);

    /** Every membership of the firm, whatever its status. */
    List<FirmMembership> findMemberships(long firmId);

    Optional<FirmMembership> findMembership(long firmId, UUID membershipPublicId);

    Optional<FirmMembership> findMembershipOf(long firmId, long userId);

    /** Whether the user has an invite waiting in an active firm (added before they had an account). */
    boolean hasInvite(long userId);

    /** The user has verified their mobile: every invite they have becomes an active membership. */
    void acceptInvites(long userId, Instant at);

    /** The user's role in an active firm, if they are an active member. */
    Optional<MembershipRole> findActiveRole(long firmId, long userId);

    /** The firm's numbering rows for one financial year (may be fewer than five, or none). */
    List<DocumentSequence> findDocumentSequences(long firmId, String financialYear);

    /**
     * The numbering row of a type and year, created with {@code defaultPrefix} if missing, locked until
     * the transaction ends. Only {@code DocumentNumberAllocator} calls it (LayerRulesTest rule 16).
     */
    DocumentSequence lockDocumentSequence(long firmId, DocumentType type, String financialYear, String defaultPrefix);

    /** Only {@code DocumentNumberAllocator} calls it (LayerRulesTest rule 16). */
    DocumentSequence saveDocumentSequence(DocumentSequence sequence);
}
