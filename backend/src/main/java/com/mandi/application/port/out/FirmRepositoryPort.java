package com.mandi.application.port.out;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mandi.domain.entity.firm.Firm;
import com.mandi.domain.entity.firm.Godown;
import com.mandi.domain.entity.identity.FirmMembership;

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
}
