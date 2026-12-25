package com.mandi.infrastructure.persistence;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import com.mandi.application.port.out.StockMovementCriteria;
import com.mandi.application.port.out.StockMovementPage;
import com.mandi.application.port.out.StockMovementView;
import com.mandi.application.port.out.StockRecordRepositoryPort;
import com.mandi.domain.entity.stock.StockAdjustment;
import com.mandi.domain.entity.stock.StockBagCorrection;
import com.mandi.domain.entity.stock.StockBalance;
import com.mandi.domain.entity.stock.StockTransfer;
import com.mandi.infrastructure.persistence.jpa.StockAdjustmentCommandRepository;
import com.mandi.infrastructure.persistence.jpa.StockBagCorrectionCommandRepository;
import com.mandi.infrastructure.persistence.jpa.StockQueryRepository;
import com.mandi.infrastructure.persistence.jpa.StockTransferCommandRepository;

@Component
class StockRecordRepositoryAdapter implements StockRecordRepositoryPort {

    /** Stand-ins for "no date filter". */
    private static final LocalDate EARLIEST = LocalDate.of(1900, 1, 1);
    private static final LocalDate LATEST = LocalDate.of(9999, 12, 31);

    private final StockTransferCommandRepository transfers;
    private final StockAdjustmentCommandRepository adjustments;
    private final StockBagCorrectionCommandRepository bagCorrections;
    private final StockQueryRepository queries;

    StockRecordRepositoryAdapter(StockTransferCommandRepository transfers, StockAdjustmentCommandRepository adjustments,
                                 StockBagCorrectionCommandRepository bagCorrections, StockQueryRepository queries) {
        this.transfers = transfers;
        this.adjustments = adjustments;
        this.bagCorrections = bagCorrections;
        this.queries = queries;
    }

    @Override
    public StockTransfer saveTransfer(StockTransfer transfer) {
        Objects.requireNonNull(transfer.getFirmId(), "firmId");
        return transfers.saveAndFlush(transfer);
    }

    @Override
    public Optional<StockTransfer> lockTransfer(long firmId, UUID publicId) {
        return queries.lockTransfer(firmId, publicId);
    }

    @Override
    public List<StockTransfer> findTransfersById(long firmId, Collection<Long> ids) {
        return ids.isEmpty() ? List.of() : queries.findTransfersById(firmId, ids);
    }

    @Override
    public StockAdjustment saveAdjustment(StockAdjustment adjustment) {
        Objects.requireNonNull(adjustment.getFirmId(), "firmId");
        return adjustments.saveAndFlush(adjustment);
    }

    @Override
    public Optional<StockAdjustment> lockAdjustment(long firmId, UUID publicId) {
        return queries.lockAdjustment(firmId, publicId);
    }

    @Override
    public List<StockAdjustment> findAdjustmentsById(long firmId, Collection<Long> ids) {
        return ids.isEmpty() ? List.of() : queries.findAdjustmentsById(firmId, ids);
    }

    @Override
    public StockBagCorrection saveBagCorrection(StockBagCorrection correction) {
        Objects.requireNonNull(correction.getFirmId(), "firmId");
        return bagCorrections.saveAndFlush(correction);
    }

    @Override
    public Optional<StockBagCorrection> lockBagCorrection(long firmId, UUID publicId) {
        return queries.lockBagCorrection(firmId, publicId);
    }

    @Override
    public List<StockBagCorrection> findBagCorrectionsById(long firmId, Collection<Long> ids) {
        return ids.isEmpty() ? List.of() : queries.findBagCorrectionsById(firmId, ids);
    }

    @Override
    public List<StockBalance> findHoldings(long firmId, Long godownId, Long cropId) {
        return queries.findHoldings(firmId, godownId, cropId);
    }

    @Override
    public StockMovementPage searchMovements(long firmId, StockMovementCriteria c) {
        LocalDate from = c.from() == null ? EARLIEST : c.from();
        LocalDate to = c.to() == null ? LATEST : c.to();
        Page<StockMovementView> found = queries.searchMovements(firmId, from, to, c.godownId(), c.cropId(), c.type(),
                PageRequest.of(c.page(), c.size()));
        return new StockMovementPage(found.getContent(), found.getTotalElements());
    }
}
