package com.mandi.application.service.purchase;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.FindSameParchiUseCase;
import com.mandi.application.port.in.GetPurchaseSettingsUseCase;
import com.mandi.application.port.in.GetPurchaseUseCase;
import com.mandi.application.port.in.ListPurchasesUseCase;
import com.mandi.application.port.in.dto.PurchaseListResult;
import com.mandi.application.port.in.dto.PurchaseQuery;
import com.mandi.application.port.in.dto.PurchaseResult;
import com.mandi.application.port.in.dto.PurchaseSettingsQuery;
import com.mandi.application.port.in.dto.PurchaseSettingsResult;
import com.mandi.application.port.in.dto.PurchasesQuery;
import com.mandi.application.port.in.dto.SameParchiQuery;
import com.mandi.application.port.in.dto.SameParchiResult;
import com.mandi.application.port.out.CropRepositoryPort;
import com.mandi.application.port.out.CropView;
import com.mandi.application.port.out.PartyRepositoryPort;
import com.mandi.application.port.out.PurchasePage;
import com.mandi.application.port.out.PurchaseRepositoryPort;
import com.mandi.application.port.out.PurchaseSearchCriteria;
import com.mandi.application.service.export.ExportRows;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.application.service.firm.MandiSettingsAccess;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.calculation.PurchaseSettings;
import com.mandi.domain.entity.parties.Party;
import com.mandi.domain.entity.purchase.Purchase;
import com.mandi.domain.entity.settings.FirmMandi;
import com.mandi.domain.enums.PartyType;
import com.mandi.domain.policy.BusinessCalendar;
import com.mandi.domain.enums.Permission;

/**
 * Reading purchases (PRD 9, 19.2): the rules a new purchase calculates with, the register and
 * one purchase. Each action needs its permission.
 */
@Service
class PurchaseQueryService implements GetPurchaseSettingsUseCase, ListPurchasesUseCase, GetPurchaseUseCase,
        FindSameParchiUseCase {

    private static final int DEFAULT_PAGE_SIZE = 25;
    private static final int MAX_PAGE_SIZE = 100;
    /** Enough to warn; the form does not list every bill of a much used number. */
    private static final int MAX_SAME_PARCHI = 3;

    private final FirmAccess access;
    private final MandiSettingsAccess mandiAccess;
    private final CropRepositoryPort crops;
    private final PartyRepositoryPort parties;
    private final PurchaseRepositoryPort purchases;
    private final PurchaseCalculations calculations;
    private final PurchaseViews views;

    PurchaseQueryService(FirmAccess access, MandiSettingsAccess mandiAccess, CropRepositoryPort crops,
                         PartyRepositoryPort parties, PurchaseRepositoryPort purchases, PurchaseCalculations calculations,
                         PurchaseViews views) {
        this.access = access;
        this.mandiAccess = mandiAccess;
        this.crops = crops;
        this.parties = parties;
        this.purchases = purchases;
        this.calculations = calculations;
        this.views = views;
    }

    @Override
    @Transactional(readOnly = true)
    public PurchaseSettingsResult get(PurchaseSettingsQuery q) {
        Long firmId = q.firmId();
        access.requireAny(firmId, q.actorUserId(),
                Permission.PURCHASE_DRAFT, Permission.PURCHASE_EDIT_OTHERS_DRAFTS, Permission.PURCHASE_CONFIRM, Permission.PURCHASE_CALCULATOR);
        if (q.mandiId() == null) {
            throw ApiException.of(MandiErrorCode.MANDI_NOT_FOUND);
        }
        FirmMandi firmMandi = mandiAccess.firmMandi(firmId, q.mandiId());
        Long cropId = q.cropId() == null ? null : crops.findForFirm(firmId, q.cropId()).map(CropView::cropId)
                .orElseThrow(() -> ApiException.of(MandiErrorCode.CROP_NOT_FOUND));
        LocalDate date = q.date() == null ? mandiAccess.today() : q.date();

        return toResult(q.mandiId(), q.cropId(), date, calculations.rules(firmId, firmMandi, cropId, date));
    }

    /** The rules worked out for a mandi, crop and date, as the screens get them. Shared with the settings bundle. */
    static PurchaseSettingsResult toResult(UUID mandiId, UUID cropId, LocalDate date, PurchaseCalculations.Rules rules) {
        PurchaseSettings s = rules.settings();
        List<PurchaseSettingsResult.Charge> charges = s.charges().stream()
                .map(c -> new PurchaseSettingsResult.Charge(rules.chargeRules().get(c.id()).getPublicId(), c.nameEn(),
                        c.nameHi(), c.basis(), c.rate(), c.treatment(), c.autoApply(),
                        c.expenseCategory() == null ? null : UUID.fromString(c.expenseCategory())))
                .toList();
        List<PurchaseSettingsResult.Rounding> rounding = s.rounding().entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(e -> new PurchaseSettingsResult.Rounding(e.getKey(), e.getValue().precision(), e.getValue().method()))
                .toList();
        return new PurchaseSettingsResult(mandiId, cropId, date,
                s.bagWeightDefault() == null ? null
                        : new PurchaseSettingsResult.BagWeightDefault(s.bagWeightDefault().value(), s.bagWeightDefault().source()),
                s.weightDeductions().stream().map(w -> new PurchaseSettingsResult.WeightDeduction(w.basis(), w.value())).toList(),
                s.amountWeightBasis(), charges, rounding, s.partBag().mode(), s.partBag().minKg());
    }

    @Override
    @Transactional(readOnly = true)
    public PurchaseListResult list(PurchasesQuery q) {
        Long firmId = q.firmId();
        FirmAccess.Member member = access.requireAny(firmId, q.actorUserId(),
                Permission.PURCHASE_VIEW, Permission.REPORT_PURCHASE_REGISTER);
        if (q.export()) {
            access.require(firmId, q.actorUserId(), Permission.REPORT_EXPORT);
        }
        int page = q.export() || q.page() == null || q.page() < 1 ? 1 : q.page();
        int size = q.export() ? ExportRows.MAX
                : q.size() == null || q.size() < 1 ? DEFAULT_PAGE_SIZE : Math.min(q.size(), MAX_PAGE_SIZE);

        // A filter on something the firm does not have matches nothing.
        Optional<Long> firmMandiId = q.mandiId() == null ? Optional.empty()
                : mandiAccess.findFirmMandi(firmId, q.mandiId()).map(FirmMandi::getId);
        Optional<Long> cropId = q.cropId() == null ? Optional.empty()
                : crops.findForFirm(firmId, q.cropId()).map(CropView::cropId);
        Optional<Long> farmerId = q.farmerId() == null ? Optional.empty()
                : parties.find(firmId, PartyType.FARMER, q.farmerId()).map(Party::getId);
        if ((q.mandiId() != null && firmMandiId.isEmpty()) || (q.cropId() != null && cropId.isEmpty())
                || (q.farmerId() != null && farmerId.isEmpty())) {
            return new PurchaseListResult(List.of(), 0, page, size);
        }
        String search = q.search() == null || q.search().isBlank() ? null : q.search().strip();
        PurchasePage found = purchases.search(firmId, new PurchaseSearchCriteria(q.from(), q.to(), firmMandiId.orElse(null),
                cropId.orElse(null), farmerId.orElse(null), search, q.status(), q.paymentStatus(), q.stockStatus(), page - 1, size));
        if (q.export()) {
            ExportRows.check(found.total());
        }
        return new PurchaseListResult(views.items(firmId, found.items(), member, q.actorUserId()), found.total(),
                page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public SameParchiResult find(SameParchiQuery q) {
        Long firmId = q.firmId();
        access.requireAny(firmId, q.actorUserId(),
                Permission.PURCHASE_DRAFT, Permission.PURCHASE_EDIT_OTHERS_DRAFTS, Permission.PURCHASE_CONFIRM);
        String number = PurchaseFields.tidy(q.number());
        Optional<Long> firmMandiId = mandiAccess.findFirmMandi(firmId, q.mandiId()).map(FirmMandi::getId);
        if (number == null || firmMandiId.isEmpty()) {
            return new SameParchiResult(List.of());
        }
        LocalDate yearStart = BusinessCalendar.financialYearStart(q.date());
        List<Purchase> same = purchases.findSameParchi(firmId, firmMandiId.get(), number, yearStart,
                        yearStart.plusYears(1).minusDays(1), MAX_SAME_PARCHI + 1).stream()
                .filter(p -> !p.getPublicId().equals(q.exceptId()))
                .limit(MAX_SAME_PARCHI).toList();
        List<Long> farmerIds = same.stream().map(Purchase::getFarmerId).filter(Objects::nonNull).distinct().toList();
        Map<Long, String> farmers = farmerIds.isEmpty() ? Map.of() : parties.findAllById(firmId, farmerIds).stream()
                .collect(Collectors.toMap(Party::getId, Party::getName));
        return new SameParchiResult(same.stream().map(p -> new SameParchiResult.Item(p.getPublicId(), p.getPurchaseNo(),
                p.getPurchaseDate(), p.getStatus(), p.getFarmerId() == null ? null : farmers.get(p.getFarmerId()))).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public PurchaseResult get(PurchaseQuery q) {
        FirmAccess.Member member = access.require(q.firmId(), q.actorUserId(), Permission.PURCHASE_VIEW);
        Purchase p = purchases.find(q.firmId(), q.purchaseId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.PURCHASE_NOT_FOUND));
        return views.detail(p, member, q.actorUserId());
    }
}
