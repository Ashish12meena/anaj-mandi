package com.mandi.infrastructure.persistence;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.mandi.application.port.out.StockRepositoryPort;
import com.mandi.domain.entity.stock.StockBalance;
import com.mandi.domain.entity.stock.StockMovement;
import com.mandi.domain.enums.StockSourceType;
import com.mandi.infrastructure.persistence.jpa.StockBalanceCommandRepository;
import com.mandi.infrastructure.persistence.jpa.StockMovementCommandRepository;
import com.mandi.infrastructure.persistence.jpa.StockQueryRepository;

@Component
class StockRepositoryAdapter implements StockRepositoryPort {

    private final StockMovementCommandRepository movements;
    private final StockBalanceCommandRepository balances;
    private final StockQueryRepository queries;

    StockRepositoryAdapter(StockMovementCommandRepository movements, StockBalanceCommandRepository balances,
                           StockQueryRepository queries) {
        this.movements = movements;
        this.balances = balances;
        this.queries = queries;
    }

    @Override
    public StockMovement saveMovement(StockMovement movement) {
        return movements.saveAndFlush(movement);
    }

    @Override
    public StockBalance lockBalance(long firmId, long godownId, long cropId) {
        balances.ensureRow(firmId, godownId, cropId);
        return balances.lock(firmId, godownId, cropId).orElseThrow();
    }

    @Override
    public StockBalance saveBalance(StockBalance balance) {
        return balances.saveAndFlush(balance);
    }

    @Override
    public Optional<StockBalance> findBalance(long firmId, long godownId, long cropId) {
        return queries.findBalance(firmId, godownId, cropId);
    }

    @Override
    public Optional<StockMovement> findMovement(long firmId, StockSourceType sourceType, long sourceId) {
        return queries.findMovement(firmId, sourceType, sourceId);
    }

    @Override
    public List<StockMovement> findMovements(long firmId, StockSourceType sourceType, long sourceId) {
        return queries.findMovements(firmId, sourceType, sourceId);
    }
}
