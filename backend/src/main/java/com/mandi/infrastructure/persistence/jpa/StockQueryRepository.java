package com.mandi.infrastructure.persistence.jpa;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.mandi.application.port.out.StockMovementView;
import com.mandi.domain.entity.stock.StockAdjustment;
import com.mandi.domain.entity.stock.StockBagCorrection;
import com.mandi.domain.entity.stock.StockBalance;
import com.mandi.domain.entity.stock.StockMovement;
import com.mandi.domain.entity.stock.StockTransfer;
import com.mandi.domain.enums.MovementType;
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

    @Query("""
            select m from StockMovement m
            where m.firmId = :firmId and m.sourceType = :sourceType and m.sourceId = :sourceId
              and m.reversesMovementId is null
            order by m.id""")
    List<StockMovement> findMovements(@Param("firmId") Long firmId, @Param("sourceType") StockSourceType sourceType,
                                      @Param("sourceId") Long sourceId);

    @Query("""
            select b from StockBalance b
            where b.firmId = :firmId and b.quantityKg > 0
              and (:godownId is null or b.godownId = :godownId)
              and (:cropId is null or b.cropId = :cropId)""")
    List<StockBalance> findHoldings(@Param("firmId") Long firmId, @Param("godownId") Long godownId,
                                    @Param("cropId") Long cropId);

    /**
     * The movement register, newest first (date, then the order made), each with its holding's
     * balance after it: the sum of that godown + crop's movements up to it in the same order.
     * {@code from} and {@code to} are always given (the driver cannot type a null date here).
     */
    @Query(value = """
            select new com.mandi.application.port.out.StockMovementView(m.id, m.movementDate, m.movementType,
                   m.godownId, m.cropId, m.quantityKg, m.bagCount, m.costPerKg, m.totalCost, m.sourceType, m.sourceId,
                   m.reversesMovementId,
                   (select sum(x.quantityKg) from StockMovement x
                    where x.firmId = m.firmId and x.godownId = m.godownId and x.cropId = m.cropId
                      and (x.movementDate < m.movementDate or (x.movementDate = m.movementDate and x.id <= m.id))))
            from StockMovement m
            where m.firmId = :firmId
              and m.movementDate >= :from and m.movementDate <= :to
              and (:godownId is null or m.godownId = :godownId)
              and (:cropId is null or m.cropId = :cropId)
              and (:type is null or m.movementType = :type)
            order by m.movementDate desc, m.id desc""",
            countQuery = """
            select count(m) from StockMovement m
            where m.firmId = :firmId
              and m.movementDate >= :from and m.movementDate <= :to
              and (:godownId is null or m.godownId = :godownId)
              and (:cropId is null or m.cropId = :cropId)
              and (:type is null or m.movementType = :type)""")
    Page<StockMovementView> searchMovements(@Param("firmId") Long firmId, @Param("from") LocalDate from,
                                            @Param("to") LocalDate to, @Param("godownId") Long godownId,
                                            @Param("cropId") Long cropId, @Param("type") MovementType type,
                                            Pageable page);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from StockTransfer t where t.firmId = :firmId and t.publicId = :publicId")
    Optional<StockTransfer> lockTransfer(@Param("firmId") Long firmId, @Param("publicId") UUID publicId);

    @Query("select t from StockTransfer t where t.firmId = :firmId and t.id in :ids")
    List<StockTransfer> findTransfersById(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from StockAdjustment a where a.firmId = :firmId and a.publicId = :publicId")
    Optional<StockAdjustment> lockAdjustment(@Param("firmId") Long firmId, @Param("publicId") UUID publicId);

    @Query("select a from StockAdjustment a where a.firmId = :firmId and a.id in :ids")
    List<StockAdjustment> findAdjustmentsById(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from StockBagCorrection b where b.firmId = :firmId and b.publicId = :publicId")
    Optional<StockBagCorrection> lockBagCorrection(@Param("firmId") Long firmId, @Param("publicId") UUID publicId);

    @Query("select b from StockBagCorrection b where b.firmId = :firmId and b.id in :ids")
    List<StockBagCorrection> findBagCorrectionsById(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids);
}
