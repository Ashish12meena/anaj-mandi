package com.mandi.infrastructure.persistence;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import com.mandi.application.port.out.DeductionPage;
import com.mandi.application.port.out.DeductionRepositoryPort;
import com.mandi.application.port.out.DeductionSearchCriteria;
import com.mandi.domain.entity.money.FarmerAdjustmentRequest;
import com.mandi.domain.enums.AdjustmentRequestStatus;
import com.mandi.infrastructure.persistence.jpa.FarmerAdjustmentRequestCommandRepository;
import com.mandi.infrastructure.persistence.jpa.FarmerAdjustmentRequestQueryRepository;

@Component
class DeductionRepositoryAdapter implements DeductionRepositoryPort {

    private final FarmerAdjustmentRequestCommandRepository requests;
    private final FarmerAdjustmentRequestQueryRepository queries;

    DeductionRepositoryAdapter(FarmerAdjustmentRequestCommandRepository requests, FarmerAdjustmentRequestQueryRepository queries) {
        this.requests = requests;
        this.queries = queries;
    }

    @Override
    public FarmerAdjustmentRequest save(FarmerAdjustmentRequest request) {
        return requests.saveAndFlush(request);
    }

    @Override
    public Optional<FarmerAdjustmentRequest> find(long firmId, UUID publicId) {
        return queries.find(firmId, publicId);
    }

    @Override
    public Optional<FarmerAdjustmentRequest> lock(long firmId, UUID publicId) {
        return queries.lock(firmId, publicId);
    }

    @Override
    public List<FarmerAdjustmentRequest> findAllById(long firmId, Collection<Long> ids) {
        return ids.isEmpty() ? List.of() : queries.findAllById(firmId, ids);
    }

    @Override
    public DeductionPage search(long firmId, DeductionSearchCriteria c) {
        String search = c.search() == null || c.search().isBlank() ? null
                : "%" + c.search().strip().toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        Page<FarmerAdjustmentRequest> page = queries.search(firmId, c.from(), c.to(), c.farmerId(), c.purchaseId(), c.status(),
                search, PageRequest.of(c.page(), c.size()));
        Object[] pending = queries.pending(firmId, AdjustmentRequestStatus.PENDING).getFirst();
        BigDecimal pendingAmount = pending[1] == null ? BigDecimal.ZERO : (BigDecimal) pending[1];
        return new DeductionPage(page.getContent(), page.getTotalElements(), (Long) pending[0], pendingAmount.setScale(2));
    }
}
