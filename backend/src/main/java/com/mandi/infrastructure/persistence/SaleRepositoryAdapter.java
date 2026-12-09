package com.mandi.infrastructure.persistence;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import com.mandi.application.port.out.AllocationView;
import com.mandi.application.port.out.SalePage;
import com.mandi.application.port.out.SaleRepositoryPort;
import com.mandi.application.port.out.SaleSearchCriteria;
import com.mandi.domain.entity.sales.Sale;
import com.mandi.domain.enums.AllocationStatus;
import com.mandi.domain.enums.DocumentStatus;
import com.mandi.domain.enums.PaymentStatus;
import com.mandi.infrastructure.persistence.jpa.SaleCommandRepository;
import com.mandi.infrastructure.persistence.jpa.SaleQueryRepository;

@Component
class SaleRepositoryAdapter implements SaleRepositoryPort {

    private final SaleCommandRepository sales;
    private final SaleQueryRepository queries;

    SaleRepositoryAdapter(SaleCommandRepository sales, SaleQueryRepository queries) {
        this.sales = sales;
        this.queries = queries;
    }

    @Override
    public Sale save(Sale sale) {
        Objects.requireNonNull(sale.getFirmId(), "firmId");
        return sales.saveAndFlush(sale);
    }

    @Override
    public void delete(Sale sale) {
        sales.delete(sale);
        sales.flush();
    }

    @Override
    public Optional<Sale> find(long firmId, UUID publicId) {
        return queries.findByPublicId(firmId, publicId);
    }

    @Override
    public Optional<Sale> findForUpdate(long firmId, UUID publicId) {
        return queries.findByPublicIdForUpdate(firmId, publicId);
    }

    @Override
    public SalePage search(long firmId, SaleSearchCriteria c) {
        String search = c.search() == null || c.search().isBlank() ? null
                : "%" + c.search().strip().toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        Page<Sale> page = queries.search(firmId, c.from(), c.to(), c.cropId(), c.godownId(), c.clientId(), c.status(),
                c.paymentStatus(), DocumentStatus.CONFIRMED, search, PageRequest.of(c.page(), c.size()));
        return new SalePage(page.getContent(), page.getTotalElements());
    }

    @Override
    public Map<Long, BigDecimal> paidAmounts(long firmId, Collection<Long> saleIds) {
        Map<Long, BigDecimal> paid = new HashMap<>();
        if (saleIds.isEmpty()) {
            return paid;
        }
        for (Object[] row : queries.paidAmounts(firmId, saleIds, AllocationStatus.ACTIVE)) {
            paid.put((Long) row[0], (BigDecimal) row[1]);
        }
        return paid;
    }

    @Override
    public List<AllocationView> findAllocations(long firmId, long saleId) {
        return queries.findAllocations(firmId, saleId);
    }

    @Override
    public int releaseAllocations(long firmId, long saleId, long userId, Instant at) {
        return sales.releaseAllocations(firmId, saleId, userId, at, AllocationStatus.ACTIVE, AllocationStatus.RELEASED);
    }

    @Override
    public List<Sale> findUnpaid(long firmId, Long clientId) {
        return queries.findUnpaid(firmId, clientId, DocumentStatus.CONFIRMED, PaymentStatus.PAID);
    }

    @Override
    public List<Sale> lockUnpaid(long firmId, long clientId) {
        return queries.lockUnpaid(firmId, clientId, DocumentStatus.CONFIRMED, PaymentStatus.PAID);
    }

    @Override
    public List<Sale> findAllById(long firmId, Collection<Long> ids) {
        return ids.isEmpty() ? List.of() : queries.findAllById(firmId, ids);
    }

    @Override
    public List<Sale> lockAllById(long firmId, Collection<Long> ids) {
        return ids.isEmpty() ? List.of() : queries.lockAllById(firmId, ids);
    }
}
