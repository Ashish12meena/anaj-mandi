package com.mandi.application.service.purchase;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.GetPurchaseSettingsBundleUseCase;
import com.mandi.application.port.in.dto.PurchaseSettingsBundleQuery;
import com.mandi.application.port.in.dto.PurchaseSettingsBundleResult;
import com.mandi.application.port.in.dto.PurchaseSettingsResult;
import com.mandi.application.port.out.CropRepositoryPort;
import com.mandi.application.port.out.CropView;
import com.mandi.application.port.out.FirmMandiView;
import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.application.port.out.FirmSettingsRepositoryPort;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.application.service.firm.MandiSettingsAccess;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.firm.Firm;
import com.mandi.domain.entity.settings.FirmMandi;
import com.mandi.domain.enums.Permission;

/**
 * The offline calculator's settings (PRD 9.10, Data Model 11.3): for every active mandi of the firm
 * and every active crop, the rules in force today, as {@code GET /purchases/settings} gives them.
 * The device keeps the last bundle and shows "Settings as of" the time it was downloaded.
 */
@Service
class PurchaseSettingsBundleService implements GetPurchaseSettingsBundleUseCase {

    private final FirmAccess access;
    private final FirmRepositoryPort firms;
    private final FirmSettingsRepositoryPort firmSettings;
    private final MandiSettingsAccess mandiAccess;
    private final CropRepositoryPort crops;
    private final PurchaseCalculations calculations;

    PurchaseSettingsBundleService(FirmAccess access, FirmRepositoryPort firms, FirmSettingsRepositoryPort firmSettings,
                                  MandiSettingsAccess mandiAccess, CropRepositoryPort crops,
                                  PurchaseCalculations calculations) {
        this.access = access;
        this.firms = firms;
        this.firmSettings = firmSettings;
        this.mandiAccess = mandiAccess;
        this.crops = crops;
        this.calculations = calculations;
    }

    @Override
    @Transactional(readOnly = true)
    public PurchaseSettingsBundleResult get(PurchaseSettingsBundleQuery q) {
        Long firmId = q.firmId();
        access.require(firmId, q.actorUserId(), Permission.PURCHASE_CALCULATOR);
        Firm firm = firms.findFirm(firmId).orElseThrow(() -> ApiException.of(MandiErrorCode.FIRM_NOT_FOUND));
        LocalDate today = mandiAccess.today();

        List<FirmMandiView> mandis = firmSettings.findActiveFirmMandis(firmId);
        List<CropView> activeCrops = crops.findForFirm(firmId).stream().filter(CropView::isActive).toList();
        List<FirmMandi> rows = firmSettings.findFirmMandis(firmId);
        List<PurchaseSettingsResult> settings = new ArrayList<>();
        for (FirmMandiView m : mandis) {
            FirmMandi firmMandi = rows.stream().filter(r -> r.getId().equals(m.firmMandiId())).findFirst().orElseThrow();
            for (CropView c : activeCrops) {
                settings.add(PurchaseQueryService.toResult(m.mandiPublicId(), c.publicId(), today,
                        calculations.rules(firmId, firmMandi, c.cropId(), today)));
            }
        }
        return new PurchaseSettingsBundleResult(firm.getPublicId(), firm.getName(), firm.getSettingsChangedAt(), today,
                mandis.stream().map(m -> new PurchaseSettingsBundleResult.Mandi(m.mandiPublicId(), m.nameEn(), m.nameHi(),
                        m.isDefault())).toList(),
                activeCrops.stream().map(c -> new PurchaseSettingsBundleResult.Crop(c.publicId(), c.nameEn(), c.nameHi())).toList(),
                settings);
    }
}
