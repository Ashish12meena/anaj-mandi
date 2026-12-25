package com.mandi.application.service.stock;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.GetStockUseCase;
import com.mandi.application.port.in.ListStockMovementsUseCase;
import com.mandi.application.port.in.dto.StockMovementListResult;
import com.mandi.application.port.in.dto.StockMovementListResult.SourceKind;
import com.mandi.application.port.in.dto.StockMovementsQuery;
import com.mandi.application.port.in.dto.StockQuery;
import com.mandi.application.port.in.dto.StockResult;
import com.mandi.application.port.out.CropRepositoryPort;
import com.mandi.application.port.out.CropView;
import com.mandi.application.port.out.GodownRepositoryPort;
import com.mandi.application.port.out.OpeningBalanceRepositoryPort;
import com.mandi.application.port.out.PartyRepositoryPort;
import com.mandi.application.port.out.PurchaseRepositoryPort;
import com.mandi.application.port.out.SaleRepositoryPort;
import com.mandi.application.port.out.StockMovementCriteria;
import com.mandi.application.port.out.StockMovementPage;
import com.mandi.application.port.out.StockMovementView;
import com.mandi.application.port.out.StockRecordRepositoryPort;
import com.mandi.application.service.export.ExportRows;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.domain.entity.firm.Godown;
import com.mandi.domain.entity.opening.OpeningBalanceEntry;
import com.mandi.domain.entity.parties.Party;
import com.mandi.domain.entity.purchase.Purchase;
import com.mandi.domain.entity.purchase.StockReceipt;
import com.mandi.domain.entity.sales.Sale;
import com.mandi.domain.entity.stock.StockAdjustment;
import com.mandi.domain.entity.stock.StockBagCorrection;
import com.mandi.domain.entity.stock.StockBalance;
import com.mandi.domain.entity.stock.StockTransfer;
import com.mandi.domain.enums.AdjustmentReason;
import com.mandi.domain.enums.BagCorrectionReason;
import com.mandi.domain.enums.Permission;
import com.mandi.domain.enums.RecordStatus;
import com.mandi.domain.enums.StockSourceType;

/**
 * The stock screens' reads (PRD 11, 17.2, 19.3): holdings with their value, grain bought but not yet
 * received, and the movement register with what made each movement. Each action needs its permission. A filter on a
 * godown or crop the firm does not have matches nothing.
 */
@Service
class StockQueryService implements GetStockUseCase, ListStockMovementsUseCase {

    private static final int DEFAULT_PAGE_SIZE = 50;
    private static final int MAX_PAGE_SIZE = 200;

    private final StockRecordRepositoryPort records;
    private final PurchaseRepositoryPort purchases;
    private final SaleRepositoryPort sales;
    private final OpeningBalanceRepositoryPort openings;
    private final PartyRepositoryPort parties;
    private final GodownRepositoryPort godowns;
    private final CropRepositoryPort crops;
    private final StockViews views;
    private final FirmAccess access;

    StockQueryService(StockRecordRepositoryPort records, PurchaseRepositoryPort purchases, SaleRepositoryPort sales,
                      OpeningBalanceRepositoryPort openings, PartyRepositoryPort parties, GodownRepositoryPort godowns,
                      CropRepositoryPort crops, StockViews views, FirmAccess access) {
        this.records = records;
        this.purchases = purchases;
        this.sales = sales;
        this.openings = openings;
        this.parties = parties;
        this.godowns = godowns;
        this.crops = crops;
        this.views = views;
        this.access = access;
    }

    @Override
    @Transactional(readOnly = true)
    public StockResult get(StockQuery q) {
        long firmId = q.firmId();
        access.requireAny(firmId, q.actorUserId(),
                Permission.STOCK_VIEW, Permission.REPORT_STOCK);
        Optional<Long> godownId = q.godownId() == null ? Optional.empty()
                : godowns.find(firmId, q.godownId()).map(Godown::getId);
        Optional<Long> cropId = q.cropId() == null ? Optional.empty()
                : crops.findForFirm(firmId, q.cropId()).map(CropView::cropId);
        if ((q.godownId() != null && godownId.isEmpty()) || (q.cropId() != null && cropId.isEmpty())) {
            return new StockResult(List.of(), List.of());
        }
        Long godown = godownId.orElse(null);
        Long crop = cropId.orElse(null);

        List<StockBalance> held = records.findHoldings(firmId, godown, crop);
        List<Purchase> waiting = purchases.findAwaitingStock(firmId).stream()
                .filter(p -> (godown == null || godown.equals(p.getGodownId())) && (crop == null || crop.equals(p.getCropId())))
                .toList();
        Set<Long> cropIds = new HashSet<>();
        held.forEach(b -> cropIds.add(b.getCropId()));
        waiting.forEach(p -> cropIds.add(p.getCropId()));
        Map<Long, StockResult.Godown> godownNames = views.godowns(firmId);
        Map<Long, StockResult.Crop> cropNames = views.crops(cropIds);

        List<StockResult.Holding> holdings = held.stream()
                .map(b -> new StockResult.Holding(godownNames.get(b.getGodownId()), cropNames.get(b.getCropId()),
                        b.getQuantityKg(), b.getBagCount(), b.getAvgCostPerKg(), b.getTotalValue()))
                .sorted(Comparator.comparing((StockResult.Holding h) -> h.godown().name(), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(h -> h.crop().nameEn(), String.CASE_INSENSITIVE_ORDER))
                .toList();

        Map<Long, BigDecimal> received = purchases.receivedKg(firmId, waiting.stream().map(Purchase::getId).toList());
        Map<Long, Party> farmers = StockViews.byId(parties.findAllById(firmId,
                waiting.stream().map(Purchase::getFarmerId).collect(Collectors.toSet())), Party::getId);
        List<StockResult.Awaiting> awaiting = waiting.stream().map(p -> {
            BigDecimal got = received.getOrDefault(p.getId(), BigDecimal.ZERO.setScale(3));
            Party farmer = farmers.get(p.getFarmerId());
            return new StockResult.Awaiting(p.getPublicId(), p.getPurchaseNo(), p.getLotRef(), p.getPurchaseDate(),
                    farmer == null ? null : farmer.getPublicId(), farmer == null ? null : farmer.getName(),
                    p.getGodownId() == null ? null : godownNames.get(p.getGodownId()), cropNames.get(p.getCropId()),
                    p.getNetWeightKg(), got, p.getNetWeightKg().subtract(got));
        }).toList();
        return new StockResult(holdings, awaiting);
    }

    @Override
    @Transactional(readOnly = true)
    public StockMovementListResult list(StockMovementsQuery q) {
        long firmId = q.firmId();
        access.requireAny(firmId, q.actorUserId(),
                Permission.STOCK_VIEW, Permission.REPORT_STOCK);
        if (q.export()) {
            access.require(firmId, q.actorUserId(), Permission.REPORT_EXPORT);
        }
        int page = q.export() || q.page() == null || q.page() < 1 ? 1 : q.page();
        int size = q.export() ? ExportRows.MAX
                : q.size() == null || q.size() < 1 ? DEFAULT_PAGE_SIZE : Math.min(q.size(), MAX_PAGE_SIZE);
        Optional<Long> godownId = q.godownId() == null ? Optional.empty()
                : godowns.find(firmId, q.godownId()).map(Godown::getId);
        Optional<Long> cropId = q.cropId() == null ? Optional.empty()
                : crops.findForFirm(firmId, q.cropId()).map(CropView::cropId);
        if ((q.godownId() != null && godownId.isEmpty()) || (q.cropId() != null && cropId.isEmpty())) {
            return new StockMovementListResult(List.of(), 0, page, size);
        }
        StockMovementPage found = records.searchMovements(firmId, new StockMovementCriteria(q.from(), q.to(),
                godownId.orElse(null), cropId.orElse(null), q.type(), page - 1, size));
        if (q.export()) {
            ExportRows.check(found.total());
        }
        List<StockMovementView> rows = found.items();

        Map<Long, StockResult.Godown> godownNames = views.godowns(firmId);
        Map<Long, StockResult.Crop> cropNames = views.crops(rows.stream().map(StockMovementView::cropId).collect(Collectors.toSet()));
        Map<Long, StockReceipt> receipts = StockViews.byId(purchases.findReceiptsById(firmId, ids(rows, StockSourceType.STOCK_RECEIPT)),
                StockReceipt::getId);
        Map<Long, Purchase> bought = StockViews.byId(purchases.findAllById(firmId,
                receipts.values().stream().map(StockReceipt::getPurchaseId).collect(Collectors.toSet())), Purchase::getId);
        Map<Long, Sale> sold = StockViews.byId(sales.findAllById(firmId, ids(rows, StockSourceType.SALE)), Sale::getId);
        Map<Long, StockTransfer> transfers = StockViews.byId(records.findTransfersById(firmId,
                ids(rows, StockSourceType.STOCK_TRANSFER)), StockTransfer::getId);
        Map<Long, StockAdjustment> adjustments = StockViews.byId(records.findAdjustmentsById(firmId,
                ids(rows, StockSourceType.STOCK_ADJUSTMENT)), StockAdjustment::getId);
        Map<Long, StockBagCorrection> bagCorrections = StockViews.byId(records.findBagCorrectionsById(firmId,
                ids(rows, StockSourceType.STOCK_BAG_CORRECTION)), StockBagCorrection::getId);
        Map<Long, OpeningBalanceEntry> opening = StockViews.byId(openings.findAllById(firmId,
                ids(rows, StockSourceType.OPENING_BALANCE_ENTRY)), OpeningBalanceEntry::getId);

        List<StockMovementListResult.Movement> items = rows.stream().map(m -> {
            SourceKind kind = null;
            UUID sourceId = null;
            String ref = null;
            StockResult.Godown other = null;
            AdjustmentReason reason = null;
            BagCorrectionReason bagReason = null;
            RecordStatus status = null;
            switch (m.sourceType()) {
                case STOCK_RECEIPT -> {
                    kind = SourceKind.PURCHASE;
                    StockReceipt r = receipts.get(m.sourceId());
                    Purchase p = r == null ? null : bought.get(r.getPurchaseId());
                    if (p != null) {
                        sourceId = p.getPublicId();
                        ref = p.getPurchaseNo();
                    }
                }
                case SALE -> {
                    kind = SourceKind.SALE;
                    Sale s = sold.get(m.sourceId());
                    if (s != null) {
                        sourceId = s.getPublicId();
                        ref = s.getSaleNo();
                    }
                }
                case STOCK_TRANSFER -> {
                    kind = SourceKind.TRANSFER;
                    StockTransfer t = transfers.get(m.sourceId());
                    if (t != null) {
                        sourceId = t.getPublicId();
                        status = t.getStatus();
                        other = godownNames.get(m.godownId().equals(t.getFromGodownId()) ? t.getToGodownId() : t.getFromGodownId());
                    }
                }
                case STOCK_ADJUSTMENT -> {
                    kind = SourceKind.ADJUSTMENT;
                    StockAdjustment a = adjustments.get(m.sourceId());
                    if (a != null) {
                        sourceId = a.getPublicId();
                        status = a.getStatus();
                        reason = a.getReason();
                    }
                }
                case STOCK_BAG_CORRECTION -> {
                    kind = SourceKind.BAG_CORRECTION;
                    StockBagCorrection b = bagCorrections.get(m.sourceId());
                    if (b != null) {
                        sourceId = b.getPublicId();
                        status = b.getStatus();
                        bagReason = b.getReason();
                    }
                }
                case OPENING_BALANCE_ENTRY -> {
                    kind = SourceKind.OPENING_BALANCE;
                    OpeningBalanceEntry e = opening.get(m.sourceId());
                    if (e != null) {
                        sourceId = e.getPublicId();
                    }
                }
            }
            return new StockMovementListResult.Movement(m.date(), m.type(), godownNames.get(m.godownId()),
                    cropNames.get(m.cropId()), m.quantityKg(), m.bagCount(), m.costPerKg(), m.totalCost(), m.balanceKg(),
                    kind, sourceId, ref, other, reason, bagReason, status, m.reversesMovementId() != null);
        }).toList();
        return new StockMovementListResult(items, found.total(), page, size);
    }

    private static Collection<Long> ids(List<StockMovementView> rows, StockSourceType type) {
        return rows.stream().filter(m -> m.sourceType() == type).map(StockMovementView::sourceId).collect(Collectors.toSet());
    }
}
