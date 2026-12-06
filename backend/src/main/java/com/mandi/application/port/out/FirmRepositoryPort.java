package com.mandi.application.port.out;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mandi.domain.entity.firm.DocumentSequence;
import com.mandi.domain.entity.firm.Firm;
import com.mandi.domain.entity.firm.Godown;
import com.mandi.domain.entity.identity.FirmMembership;
import com.mandi.domain.enums.MembershipRole;

/** Firms, memberships and godowns (sql/v1/02_firm.sql). */
public interface FirmRepositoryPort {

    Firm saveFirm(Firm firm);

    FirmMembership saveMembership(FirmMembership membership);

    Godown saveGodown(Godown godown);

    /** The firms this user can open, most recently used first. */
    List<UserFirmView> findOpenableFirms(long userId);

    /** One firm this user can open, by its public id; empty if not a member (or not active). */
    Optional<UserFirmView> findOpenableFirm(long userId, UUID firmPublicId);

    /** Records that the user is working in the firm (Settings -> Users, "last active"). */
    void touchMembership(long firmId, long userId, Instant at);

    Optional<Firm> findFirm(long firmId);

    /** The user's role in an active firm, if they are an active member. */
    Optional<MembershipRole> findActiveRole(long firmId, long userId);

    /** Active godowns, the default first, then by name. */
    List<Godown> findActiveGodowns(long firmId);

    Optional<Godown> findGodown(long firmId, UUID godownPublicId);

    /**
     * Makes this godown the firm's only default godown. Runs as bulk updates: entities read
     * earlier in the transaction are flushed first and detached afterwards, so read again.
     */
    void makeDefaultGodown(long firmId, long godownId, long actorUserId, Instant at);

    /** The firm's numbering rows for one financial year (may be fewer than five, or none). */
    List<DocumentSequence> findDocumentSequences(long firmId, String financialYear);
}
