package com.mandi.application.service.purchase;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.RecordPurchasePrintUseCase;
import com.mandi.application.port.in.UpdatePurchaseDetailsUseCase;
import com.mandi.application.port.in.dto.PrintPurchaseCommand;
import com.mandi.application.port.in.dto.PurchaseResult;
import com.mandi.application.port.in.dto.UpdatePurchaseDetailsCommand;
import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.application.port.out.PurchaseRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.application.service.period.PeriodGuard;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.firm.Firm;
import com.mandi.domain.entity.purchase.Purchase;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.Language;
import com.mandi.domain.enums.Permission;
import com.mandi.domain.enums.PrintDocumentType;
import com.mandi.domain.enums.PrintFormat;

/**
 * What may still happen to a purchase once it has a number: its record-only details change (PRD
 * 9.9: never an amount, each change in the audit log, not while its date is locked), and its bill
 * is printed (PRD 10.3: every print and reprint is logged). Each action needs its permission.
 */
@Service
class PurchaseRecordService implements UpdatePurchaseDetailsUseCase, RecordPurchasePrintUseCase {

    private final PurchaseRepositoryPort purchases;
    private final FirmRepositoryPort firms;
    private final FirmAccess access;
    private final PeriodGuard periods;
    private final AuditRecorder audit;
    private final PurchaseViews views;

    PurchaseRecordService(PurchaseRepositoryPort purchases, FirmRepositoryPort firms, FirmAccess access,
                          PeriodGuard periods, AuditRecorder audit, PurchaseViews views) {
        this.purchases = purchases;
        this.firms = firms;
        this.access = access;
        this.periods = periods;
        this.audit = audit;
        this.views = views;
    }

    @Override
    @Transactional
    public PurchaseResult update(UpdatePurchaseDetailsCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        FirmAccess.Member member = access.requireAny(firmId, actor, Permission.PURCHASE_DRAFT, Permission.PURCHASE_CONFIRM);
        Purchase p = purchases.findForUpdate(firmId, c.purchaseId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.PURCHASE_NOT_FOUND));
        if (p.isDraft()) {
            throw ApiException.of(MandiErrorCode.PURCHASE_NOT_CONFIRMED);
        }
        List<FieldViolation> problems = new ArrayList<>();
        Map<String, String> after = new LinkedHashMap<>();
        after.put("variety", PurchaseFields.text(problems, "variety", c.variety(), false));
        after.put("qualityNote", PurchaseFields.text(problems, "qualityNote", c.qualityNote(), false));
        after.put("lotRef", PurchaseFields.text(problems, "lotRef", c.lotRef(), false));
        after.put("vehicleNo", PurchaseFields.text(problems, "vehicleNo", c.vehicleNo(), false));
        after.put("weighmentRef", PurchaseFields.text(problems, "weighmentRef", c.weighmentRef(), false));
        after.put("notes", PurchaseFields.text(problems, "notes", c.notes(), true));
        PurchaseFields.throwIfAny(problems);
        periods.requireOpen(firmId, p.getPurchaseDate());

        Map<String, String> before = new LinkedHashMap<>();
        before.put("variety", p.getVariety());
        before.put("qualityNote", p.getQualityNote());
        before.put("lotRef", p.getLotRef());
        before.put("vehicleNo", p.getVehicleNo());
        before.put("weighmentRef", p.getWeighmentRef());
        before.put("notes", p.getNotes());
        Map<String, Object> changedBefore = new LinkedHashMap<>();
        Map<String, Object> changedAfter = new LinkedHashMap<>();
        before.forEach((k, v) -> {
            if (!Objects.equals(v, after.get(k))) {
                changedBefore.put(k, v);
                changedAfter.put(k, after.get(k));
            }
        });
        if (!changedAfter.isEmpty()) {
            p.setVariety(after.get("variety"));
            p.setQualityNote(after.get("qualityNote"));
            p.setLotRef(after.get("lotRef"));
            p.setVehicleNo(after.get("vehicleNo"));
            p.setWeighmentRef(after.get("weighmentRef"));
            p.setNotes(after.get("notes"));
            p.setUpdatedBy(actor);
            p = purchases.save(p);
            audit.record(firmId, actor, PurchaseDraftService.ENTITY, p.getId(), AuditAction.UPDATE, changedBefore,
                    changedAfter, null);
        }
        return views.detail(p, member, actor);
    }

    @Override
    @Transactional
    public void printed(PrintPurchaseCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        access.require(firmId, actor, Permission.PURCHASE_PRINT);
        Purchase p = purchases.find(firmId, c.purchaseId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.PURCHASE_NOT_FOUND));
        if (p.isDraft()) {
            throw ApiException.of(MandiErrorCode.PURCHASE_NOT_CONFIRMED);
        }
        Firm firm = firms.findFirm(firmId).orElseThrow(() -> ApiException.of(MandiErrorCode.FIRM_NOT_FOUND));
        Language language = c.language() != null ? c.language() : firm.getDefaultBillLanguage();
        PrintFormat format = c.format() != null ? c.format() : PrintFormat.A4;
        audit.printed(firmId, actor, PrintDocumentType.PURCHASE_BILL, p.getId(), PurchaseDraftService.ENTITY, language,
                format);
    }
}
