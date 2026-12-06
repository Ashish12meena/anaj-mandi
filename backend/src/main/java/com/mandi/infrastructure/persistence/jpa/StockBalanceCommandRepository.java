package com.mandi.infrastructure.persistence.jpa;

import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mandi.domain.entity.stock.StockBalance;
import com.mandi.domain.entity.stock.StockBalanceId;

/** Writes to {@code stock_balances}: always under a row lock. */
public interface StockBalanceCommandRepository extends JpaRepository<StockBalance, StockBalanceId> {

    /** Creates the zero row if it is missing; two callers at once both end up with the one row. */
    @Modifying(flushAutomatically = true)
    @Query(value = """
            INSERT INTO stock_balances (firm_id, godown_id, crop_id) VALUES (:firmId, :godownId, :cropId)
            ON CONFLICT DO NOTHING""", nativeQuery = true)
    int ensureRow(@Param("firmId") Long firmId, @Param("godownId") Long godownId, @Param("cropId") Long cropId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from StockBalance b where b.firmId = :firmId and b.godownId = :godownId and b.cropId = :cropId")
    Optional<StockBalance> lock(@Param("firmId") Long firmId, @Param("godownId") Long godownId, @Param("cropId") Long cropId);
}
