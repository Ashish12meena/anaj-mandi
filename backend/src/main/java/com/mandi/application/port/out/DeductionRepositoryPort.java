package com.mandi.application.port.out;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mandi.domain.entity.money.FarmerAdjustmentRequest;

/** Additional farmer deductions (db/migration/V1_11__money.sql, farmer_adjustment_requests). */
public interface DeductionRepositoryPort {

    /** Saves and flushes, so a database rule fails here. */
    FarmerAdjustmentRequest save(FarmerAdjustmentRequest request);

    Optional<FarmerAdjustmentRequest> find(long firmId, UUID publicId);

    /** One request, locked until the transaction ends (approving, rejecting or cancelling it). */
    Optional<FarmerAdjustmentRequest> lock(long firmId, UUID publicId);

    List<FarmerAdjustmentRequest> findAllById(long firmId, Collection<Long> ids);

    /** Newest first (request date, then id). */
    DeductionPage search(long firmId, DeductionSearchCriteria criteria);
}
