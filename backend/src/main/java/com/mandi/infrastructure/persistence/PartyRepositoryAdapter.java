package com.mandi.infrastructure.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.mandi.application.port.out.PartyBalanceView;
import com.mandi.application.port.out.PartyRepositoryPort;
import com.mandi.domain.entity.parties.Party;
import com.mandi.domain.enums.PartyType;
import com.mandi.infrastructure.persistence.jpa.PartyCommandRepository;
import com.mandi.infrastructure.persistence.jpa.PartyQueryRepository;

@Component
class PartyRepositoryAdapter implements PartyRepositoryPort {

    private final PartyCommandRepository parties;
    private final PartyQueryRepository query;

    PartyRepositoryAdapter(PartyCommandRepository parties, PartyQueryRepository query) {
        this.parties = parties;
        this.query = query;
    }

    @Override
    public Party save(Party party) {
        Objects.requireNonNull(party.getFirmId(), "firmId");
        Objects.requireNonNull(party.getPartyType(), "partyType");
        return parties.saveAndFlush(party);
    }

    @Override
    public List<Party> findAll(long firmId, PartyType type) {
        return query.findAll(firmId, Objects.requireNonNull(type, "type"));
    }

    @Override
    public List<Party> findAllById(long firmId, Collection<Long> ids) {
        return ids.isEmpty() ? List.of() : query.findAllById(firmId, ids);
    }

    @Override
    public Optional<Party> find(long firmId, PartyType type, UUID partyPublicId) {
        return query.findByPublicId(firmId, Objects.requireNonNull(type, "type"),
                Objects.requireNonNull(partyPublicId, "partyPublicId"));
    }

    @Override
    public Optional<Party> findForUpdate(long firmId, PartyType type, UUID partyPublicId) {
        return query.findByPublicIdForUpdate(firmId, Objects.requireNonNull(type, "type"),
                Objects.requireNonNull(partyPublicId, "partyPublicId"));
    }

    @Override
    public List<Party> findByMobile(long firmId, String mobile, Long exceptPartyId) {
        return query.findByMobile(firmId, Objects.requireNonNull(mobile, "mobile"), exceptPartyId);
    }

    @Override
    public List<PartyBalanceView> findBalances(long firmId) {
        return query.findBalances(firmId);
    }

    @Override
    public Optional<PartyBalanceView> findBalance(long firmId, long partyId) {
        return query.findBalance(firmId, partyId);
    }
}
