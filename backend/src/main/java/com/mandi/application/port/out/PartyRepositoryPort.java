package com.mandi.application.port.out;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mandi.domain.entity.parties.Party;
import com.mandi.domain.enums.PartyType;

/** A firm's farmers and clients (db/migration/V1_04__parties.sql) and their journal balances (db/migration/V1_05__ledger.sql). */
public interface PartyRepositoryPort {

    Party save(Party party);

    /** Every party of this type in the firm, active or not, by name. */
    List<Party> findAll(long firmId, PartyType type);

    Optional<Party> find(long firmId, PartyType type, UUID partyPublicId);

    /** The firm's parties with these ids, of any type, active or not. */
    List<Party> findAllById(long firmId, Collection<Long> ids);

    /** The party, locked until the transaction ends (deactivating waits for postings to it, and back). */
    Optional<Party> findForUpdate(long firmId, PartyType type, UUID partyPublicId);

    /** Farmers and clients of the firm with this stored mobile number (+91...), except one, by name. */
    List<Party> findByMobile(long firmId, String mobile, Long exceptPartyId);

    /** One row for every party of the firm that has journal lines. */
    List<PartyBalanceView> findBalances(long firmId);

    Optional<PartyBalanceView> findBalance(long firmId, long partyId);
}
