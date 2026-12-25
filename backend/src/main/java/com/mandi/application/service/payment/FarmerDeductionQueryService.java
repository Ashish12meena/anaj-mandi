package com.mandi.application.service.payment;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.GetDeductionUseCase;
import com.mandi.application.port.in.ListDeductionsUseCase;
import com.mandi.application.port.in.dto.DeductionListResult;
import com.mandi.application.port.in.dto.DeductionQuery;
import com.mandi.application.port.in.dto.DeductionResult;
import com.mandi.application.port.in.dto.DeductionsQuery;
import com.mandi.application.port.out.DeductionPage;
import com.mandi.application.port.out.DeductionRepositoryPort;
import com.mandi.application.port.out.DeductionSearchCriteria;
import com.mandi.application.port.out.PartyRepositoryPort;
import com.mandi.application.port.out.PurchaseRepositoryPort;
import com.mandi.application.service.export.ExportRows;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.parties.Party;
import com.mandi.domain.entity.purchase.Purchase;
import com.mandi.domain.enums.PartyType;
import com.mandi.domain.enums.Permission;

/** Reading additional deductions (PRD 12.4-12.6). Each action needs its permission. */
@Service
class FarmerDeductionQueryService implements ListDeductionsUseCase, GetDeductionUseCase {

    private static final int DEFAULT_PAGE_SIZE = 50;
    private static final int MAX_PAGE_SIZE = 200;

    private final DeductionRepositoryPort deductions;
    private final PartyRepositoryPort parties;
    private final PurchaseRepositoryPort purchases;
    private final DeductionViews views;
    private final FirmAccess access;

    FarmerDeductionQueryService(DeductionRepositoryPort deductions, PartyRepositoryPort parties, PurchaseRepositoryPort purchases,
                                DeductionViews views, FirmAccess access) {
        this.deductions = deductions;
        this.parties = parties;
        this.purchases = purchases;
        this.views = views;
        this.access = access;
    }

    @Override
    @Transactional(readOnly = true)
    public DeductionListResult list(DeductionsQuery q) {
        Long firmId = q.firmId();
        access.require(firmId, q.actorUserId(), Permission.DEDUCTION_VIEW);
        if (q.export()) {
            access.require(firmId, q.actorUserId(), Permission.REPORT_EXPORT);
        }
        int page = q.export() || q.page() == null || q.page() < 1 ? 1 : q.page();
        int size = q.export() ? ExportRows.MAX
                : q.size() == null || q.size() < 1 ? DEFAULT_PAGE_SIZE : Math.min(q.size(), MAX_PAGE_SIZE);

        // A filter on something the firm does not have matches nothing; the pending count still shows.
        Optional<Long> farmerId = q.farmerId() == null ? Optional.empty()
                : parties.find(firmId, PartyType.FARMER, q.farmerId()).map(Party::getId);
        Optional<Long> purchaseId = q.purchaseId() == null ? Optional.empty()
                : purchases.find(firmId, q.purchaseId()).map(Purchase::getId);
        boolean unknown = (q.farmerId() != null && farmerId.isEmpty()) || (q.purchaseId() != null && purchaseId.isEmpty());
        String search = q.search() == null || q.search().isBlank() ? null : q.search().strip();
        DeductionPage found = deductions.search(firmId, new DeductionSearchCriteria(q.from(), q.to(),
                unknown ? Long.valueOf(-1) : farmerId.orElse(null), purchaseId.orElse(null), q.status(), search,
                page - 1, size));
        if (q.export()) {
            ExportRows.check(found.total());
        }
        List<DeductionResult> items = unknown ? List.of() : views.all(firmId, found.items());
        return new DeductionListResult(items, unknown ? 0 : found.total(), page, size, found.pendingCount(),
                found.pendingAmount() == null ? BigDecimal.ZERO.setScale(2) : found.pendingAmount());
    }

    @Override
    @Transactional(readOnly = true)
    public DeductionResult get(DeductionQuery q) {
        access.require(q.firmId(), q.actorUserId(), Permission.DEDUCTION_VIEW);
        return views.one(q.firmId(), deductions.find(q.firmId(), q.deductionId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.DEDUCTION_NOT_FOUND)));
    }
}
