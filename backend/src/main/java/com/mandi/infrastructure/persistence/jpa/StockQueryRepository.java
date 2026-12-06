package com.mandi.infrastructure.persistence.jpa;

import java.util.Optional;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.mandi.domain.entity.stock.StockBalance;
import com.mandi.domain.entity.stock.StockMovement;
import com.mandi.domain.enums.StockSourceType;

/** Reads from {@code stock_movements} and {@code stock_balances}. */
public interface StockQueryRepository extends Repository<StockMovement, Long> {

    @Query("select b from StockBalance b where b.firmId = :firmId and b.godownId = :godownId and b.cropId = :cropId")
    Optional<StockBalance> findBalance(@Param("firmId") Long firmId, @Param("godownId") Long godownId,
                                       @Param("cropId") Long cropId);

    @Query("""
            select m from StockMovement m
            where m.firmId = :firmId and m.sourceType = :sourceType and m.sourceId = :sourceId
              and m.reversesMovementId is null""")
    Optional<StockMovement> findMovement(@Param("firmId") Long firmId, @Param("sourceType") StockSourceType sourceType,
                                         @Param("sourceId") Long sourceId);
}
