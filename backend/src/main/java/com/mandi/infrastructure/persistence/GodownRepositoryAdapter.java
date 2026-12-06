package com.mandi.infrastructure.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import com.mandi.application.port.out.GodownRepositoryPort;
import com.mandi.application.port.out.GodownStockView;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.firm.Godown;
import com.mandi.infrastructure.persistence.jpa.GodownCommandRepository;
import com.mandi.infrastructure.persistence.jpa.GodownQueryRepository;

@Component
class GodownRepositoryAdapter implements GodownRepositoryPort {

    private static final String NAME_INDEX = "godowns_name_uq";

    private final GodownCommandRepository godowns;
    private final GodownQueryRepository query;

    GodownRepositoryAdapter(GodownCommandRepository godowns, GodownQueryRepository query) {
        this.godowns = godowns;
        this.query = query;
    }

    @Override
    public Godown save(Godown godown) {
        Objects.requireNonNull(godown.getFirmId(), "firmId");
        try {
            return godowns.saveAndFlush(godown);
        } catch (DataIntegrityViolationException e) {
            if (String.valueOf(e.getMostSpecificCause().getMessage()).contains(NAME_INDEX)) {
                throw ApiException.of(MandiErrorCode.GODOWN_NAME_TAKEN, e);
            }
            throw e;
        }
    }

    @Override
    public List<Godown> findAll(long firmId) {
        return query.findAll(firmId);
    }

    @Override
    public List<Godown> findActive(long firmId) {
        return query.findActive(firmId);
    }

    @Override
    public Optional<Godown> find(long firmId, UUID godownPublicId) {
        return query.findByPublicId(firmId, Objects.requireNonNull(godownPublicId, "godownPublicId"));
    }

    @Override
    public Optional<Godown> findForUpdate(long firmId, UUID godownPublicId) {
        return query.findByPublicIdForUpdate(firmId, Objects.requireNonNull(godownPublicId, "godownPublicId"));
    }

    @Override
    public boolean nameTaken(long firmId, String name, Long exceptGodownId) {
        return query.nameTaken(firmId, name, exceptGodownId);
    }

    @Override
    public void makeDefault(long firmId, long godownId, long actorUserId, Instant at) {
        godowns.clearOtherDefaults(firmId, godownId, actorUserId, at);
        godowns.markDefault(firmId, godownId, actorUserId, at);
    }

    @Override
    public List<GodownStockView> findStock(long firmId) {
        return query.findStock(firmId);
    }

    @Override
    public boolean holdsStock(long firmId, long godownId) {
        return query.holdsStock(firmId, godownId);
    }
}
