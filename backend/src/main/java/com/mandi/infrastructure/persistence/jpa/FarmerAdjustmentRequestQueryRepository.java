package com.mandi.infrastructure.persistence.jpa;

import java.math.BigDecimal;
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

import com.mandi.domain.entity.money.FarmerAdjustmentRequest;
import com.mandi.domain.enums.AdjustmentRequestStatus;

/** Reads from {@code farmer_adjustment_requests}. */
public interface FarmerAdjustmentRequestQueryRepository extends Repository<FarmerAdjustmentRequest, Long> {

    String FILTER = """
            from FarmerAdjustmentRequest r join Party f on f.id = r.farmerId and f.firmId = r.firmId
            where r.firmId = :firmId
              and (cast(:from as LocalDate) is null or r.requestDate >= :from)
              and (cast(:to as LocalDate) is null or r.requestDate <= :to)
              and (:farmerId is null or r.farmerId = :farmerId)
              and (:purchaseId is null or r.purchaseId = :purchaseId)
              and (:status is null or r.status = :status)
              and (:search is null or lower(f.name) like :search or lower(r.reason) like :search)""";

    @Query("select r from FarmerAdjustmentRequest r where r.firmId = :firmId and r.publicId = :publicId")
    Optional<FarmerAdjustmentRequest> find(@Param("firmId") Long firmId, @Param("publicId") UUID publicId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from FarmerAdjustmentRequest r where r.firmId = :firmId and r.publicId = :publicId")
    Optional<FarmerAdjustmentRequest> lock(@Param("firmId") Long firmId, @Param("publicId") UUID publicId);

    @Query("select r from FarmerAdjustmentRequest r where r.firmId = :firmId and r.id in :ids")
    List<FarmerAdjustmentRequest> findAllById(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids);

    @Query(value = "select r " + FILTER + " order by r.requestDate desc, r.id desc",
            countQuery = "select count(r) " + FILTER)
    Page<FarmerAdjustmentRequest> search(@Param("firmId") Long firmId, @Param("from") LocalDate from, @Param("to") LocalDate to,
                                         @Param("farmerId") Long farmerId, @Param("purchaseId") Long purchaseId,
                                         @Param("status") AdjustmentRequestStatus status, @Param("search") String search,
                                         Pageable page);

    @Query("select count(r), sum(r.amount) from FarmerAdjustmentRequest r where r.firmId = :firmId and r.status = :pending")
    List<Object[]> pending(@Param("firmId") Long firmId, @Param("pending") AdjustmentRequestStatus pending);
}
