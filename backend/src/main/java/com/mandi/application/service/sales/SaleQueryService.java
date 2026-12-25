package com.mandi.application.service.sales;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.GetSaleSettingsUseCase;
import com.mandi.application.port.in.GetSaleUseCase;
import com.mandi.application.port.in.ListSalesUseCase;
import com.mandi.application.port.in.dto.PurchaseSettingsResult;
import com.mandi.application.port.in.dto.SaleListResult;
import com.mandi.application.port.in.dto.SaleQuery;
import com.mandi.application.port.in.dto.SaleResult;
import com.mandi.application.port.in.dto.SaleSettingsQuery;
import com.mandi.application.port.in.dto.SaleSettingsResult;
import com.mandi.application.port.in.dto.SalesQuery;
import com.mandi.application.port.out.CropRepositoryPort;
import com.mandi.application.port.out.CropView;
import com.mandi.application.port.out.GodownRepositoryPort;
import com.mandi.application.port.out.PartyRepositoryPort;
import com.mandi.application.port.out.PurchaseRepositoryPort;
import com.mandi.application.port.out.SalePage;
import com.mandi.application.port.out.SaleRepositoryPort;
import com.mandi.application.port.out.SaleSearchCriteria;
import com.mandi.application.service.export.ExportRows;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.application.service.firm.MandiSettingsAccess;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.calculation.SaleInput;
import com.mandi.domain.entity.firm.Godown;
import com.mandi.domain.entity.parties.Party;
import com.mandi.domain.entity.sales.Sale;
import com.mandi.domain.entity.settings.FirmMandi;
import com.mandi.domain.enums.PartyType;
import com.mandi.domain.enums.Permission;

/**
 * Reading sales (PRD 14, 19.4): what a new sale calculates with (the sale charges and the godown +
 * crop stock), the register and one sale. Each action needs its permission.
 */
@Service
class SaleQueryService implements GetSaleSettingsUseCase, ListSalesUseCase, GetSaleUseCase {

    private static final int DEFAULT_PAGE_SIZE = 25;
    private static final int MAX_PAGE_SIZE = 100;

    private final FirmAccess access;
    private final MandiSettingsAccess mandiAccess;
    private final CropRepositoryPort crops;
    private final GodownRepositoryPort godowns;
    private final PartyRepositoryPort parties;
    private final PurchaseRepositoryPort purchases;
    private final SaleRepositoryPort sales;
    private final SaleCalculations calculations;
    private final SaleViews views;

    SaleQueryService(FirmAccess access, MandiSettingsAccess mandiAccess, CropRepositoryPort crops,
                     GodownRepositoryPort godowns, PartyRepositoryPort parties, PurchaseRepositoryPort purchases,
                     SaleRepositoryPort sales, SaleCalculations calculations, SaleViews views) {
        this.access = access;
        this.mandiAccess = mandiAccess;
        this.crops = crops;
        this.godowns = godowns;
        this.parties = parties;
        this.purchases = purchases;
        this.sales = sales;
        this.calculations = calculations;
        this.views = views;
    }

    @Override
    @Transactional(readOnly = true)
    public SaleSettingsResult get(SaleSettingsQuery q) {
        Long firmId = q.firmId();
        access.requireAny(firmId, q.actorUserId(),
                Permission.SALE_DRAFT, Permission.SALE_EDIT_OTHERS_DRAFTS, Permission.SALE_CONFIRM);
        FirmMandi firmMandi = q.mandiId() == null ? null : mandiAccess.firmMandi(firmId, q.mandiId());
        Long cropId = q.cropId() == null ? null : crops.findForFirm(firmId, q.cropId()).map(CropView::cropId)
                .orElseThrow(() -> ApiException.of(MandiErrorCode.CROP_NOT_FOUND));
        Long godownId = q.godownId() == null ? null : godowns.find(firmId, q.godownId()).map(Godown::getId)
                .orElseThrow(() -> ApiException.of(MandiErrorCode.GODOWN_NOT_FOUND));
        LocalDate date = q.date() == null ? mandiAccess.today() : q.date();

        SaleCalculations.Rules rules = calculations.rules(firmId, firmMandi, cropId, date);
        List<PurchaseSettingsResult.Charge> charges = rules.settings().charges().stream()
                .map(c -> new PurchaseSettingsResult.Charge(rules.chargeRules().get(c.id()).getPublicId(), c.nameEn(),
                        c.nameHi(), c.basis(), c.rate(), c.treatment(), c.autoApply(),
                        c.expenseCategory() == null ? null : UUID.fromString(c.expenseCategory())))
                .toList();
        SaleInput.Stock holding = calculations.holding(firmId, godownId, cropId);
        return new SaleSettingsResult(q.mandiId(), q.cropId(), q.godownId(), date, charges,
                holding == null ? null : new SaleSettingsResult.Stock(holding.availableKg(), holding.avgCostPerKg(),
                        holding.valueRs()),
                cropId == null ? null : purchases.awaitingStockKg(firmId, cropId));
    }

    @Override
    @Transactional(readOnly = true)
    public SaleListResult list(SalesQuery q) {
        Long firmId = q.firmId();
        FirmAccess.Member member = access.requireAny(firmId, q.actorUserId(),
                Permission.SALE_VIEW, Permission.REPORT_SALES_REGISTER);
        if (q.export()) {
            access.require(firmId, q.actorUserId(), Permission.REPORT_EXPORT);
        }
        int page = q.export() || q.page() == null || q.page() < 1 ? 1 : q.page();
        int size = q.export() ? ExportRows.MAX
                : q.size() == null || q.size() < 1 ? DEFAULT_PAGE_SIZE : Math.min(q.size(), MAX_PAGE_SIZE);

        // A filter on something the firm does not have matches nothing.
        Optional<Long> cropId = q.cropId() == null ? Optional.empty()
                : crops.findForFirm(firmId, q.cropId()).map(CropView::cropId);
        Optional<Long> godownId = q.godownId() == null ? Optional.empty()
                : godowns.find(firmId, q.godownId()).map(Godown::getId);
        Optional<Long> clientId = q.clientId() == null ? Optional.empty()
                : parties.find(firmId, PartyType.CLIENT, q.clientId()).map(Party::getId);
        if ((q.cropId() != null && cropId.isEmpty()) || (q.godownId() != null && godownId.isEmpty())
                || (q.clientId() != null && clientId.isEmpty())) {
            return new SaleListResult(List.of(), 0, page, size);
        }
        String search = q.search() == null || q.search().isBlank() ? null : q.search().strip();
        SalePage found = sales.search(firmId, new SaleSearchCriteria(q.from(), q.to(), cropId.orElse(null),
                godownId.orElse(null), clientId.orElse(null), search, q.status(), q.paymentStatus(), page - 1, size));
        if (q.export()) {
            ExportRows.check(found.total());
        }
        return new SaleListResult(views.items(firmId, found.items(), member, q.actorUserId()), found.total(), page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public SaleResult get(SaleQuery q) {
        FirmAccess.Member member = access.require(q.firmId(), q.actorUserId(), Permission.SALE_VIEW);
        Sale s = sales.find(q.firmId(), q.saleId()).orElseThrow(() -> ApiException.of(MandiErrorCode.SALE_NOT_FOUND));
        return views.detail(s, member, q.actorUserId());
    }
}
