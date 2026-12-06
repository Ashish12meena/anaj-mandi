package com.mandi.infrastructure.persistence;

import org.springframework.stereotype.Component;

import com.mandi.application.port.out.PurchaseRepositoryPort;
import com.mandi.domain.enums.DocumentStatus;
import com.mandi.domain.enums.StockStatus;
import com.mandi.infrastructure.persistence.jpa.PurchaseQueryRepository;

@Component
class PurchaseRepositoryAdapter implements PurchaseRepositoryPort {

    private final PurchaseQueryRepository purchases;

    PurchaseRepositoryAdapter(PurchaseQueryRepository purchases) {
        this.purchases = purchases;
    }

    @Override
    public long countAwaitingStock(long firmId) {
        return purchases.countByStockNot(firmId, DocumentStatus.CONFIRMED, StockStatus.RECEIVED);
    }
}
