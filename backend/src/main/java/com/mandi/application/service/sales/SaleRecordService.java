package com.mandi.application.service.sales;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.RecordSalePrintUseCase;
import com.mandi.application.port.in.UpdateSaleDetailsUseCase;
import com.mandi.application.port.in.dto.PrintSaleCommand;
import com.mandi.application.port.in.dto.SaleResult;
import com.mandi.application.port.in.dto.UpdateSaleDetailsCommand;
import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.application.port.out.SaleRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.application.service.period.PeriodGuard;
import com.mandi.application.service.purchase.PurchaseFields;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.firm.Firm;
import com.mandi.domain.entity.sales.Sale;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.Language;
import com.mandi.domain.enums.Permission;
import com.mandi.domain.enums.PrintDocumentType;
import com.mandi.domain.enums.PrintFormat;

/**
 * What may still happen to a sale once it has a number: its record-only details change (vehicle,
 * client's reference, notes: db/migration/V1_08__sales.sql; never an amount, each change in the audit log,
 * not while its date is locked), and its bill is printed (PRD 10.3: every print and reprint is
 * logged). Each action needs its permission.
 */
@Service
class SaleRecordService implements UpdateSaleDetailsUseCase, RecordSalePrintUseCase {

    private final SaleRepositoryPort sales;
    private final FirmRepositoryPort firms;
    private final FirmAccess access;
    private final PeriodGuard periods;
    private final AuditRecorder audit;
    private final SaleViews views;

    SaleRecordService(SaleRepositoryPort sales, FirmRepositoryPort firms, FirmAccess access, PeriodGuard periods,
                      AuditRecorder audit, SaleViews views) {
        this.sales = sales;
        this.firms = firms;
        this.access = access;
        this.periods = periods;
        this.audit = audit;
        this.views = views;
    }

    @Override
    @Transactional
    public SaleResult update(UpdateSaleDetailsCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        FirmAccess.Member member = access.requireAny(firmId, actor, Permission.SALE_DRAFT, Permission.SALE_CONFIRM);
        Sale s = sales.findForUpdate(firmId, c.saleId()).orElseThrow(() -> ApiException.of(MandiErrorCode.SALE_NOT_FOUND));
        if (s.isDraft()) {
            throw ApiException.of(MandiErrorCode.SALE_NOT_CONFIRMED);
        }
        List<FieldViolation> problems = new ArrayList<>();
        Map<String, String> after = new LinkedHashMap<>();
        after.put("vehicleNo", PurchaseFields.text(problems, "vehicleNo", c.vehicleNo(), false));
        after.put("clientRef", PurchaseFields.text(problems, "clientRef", c.clientRef(), false));
        after.put("notes", PurchaseFields.text(problems, "notes", c.notes(), true));
        PurchaseFields.throwIfAny(problems);
        periods.requireOpen(firmId, s.getSaleDate());

        Map<String, String> before = new LinkedHashMap<>();
        before.put("vehicleNo", s.getVehicleNo());
        before.put("clientRef", s.getClientRef());
        before.put("notes", s.getNotes());
        Map<String, Object> changedBefore = new LinkedHashMap<>();
        Map<String, Object> changedAfter = new LinkedHashMap<>();
        before.forEach((k, v) -> {
            if (!Objects.equals(v, after.get(k))) {
                changedBefore.put(k, v);
                changedAfter.put(k, after.get(k));
            }
        });
        if (!changedAfter.isEmpty()) {
            s.setVehicleNo(after.get("vehicleNo"));
            s.setClientRef(after.get("clientRef"));
            s.setNotes(after.get("notes"));
            s.setUpdatedBy(actor);
            s = sales.save(s);
            audit.record(firmId, actor, SaleDraftService.ENTITY, s.getId(), AuditAction.UPDATE, changedBefore, changedAfter,
                    null);
        }
        return views.detail(s, member, actor);
    }

    @Override
    @Transactional
    public void printed(PrintSaleCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        access.require(firmId, actor, Permission.SALE_PRINT);
        Sale s = sales.find(firmId, c.saleId()).orElseThrow(() -> ApiException.of(MandiErrorCode.SALE_NOT_FOUND));
        if (s.isDraft()) {
            throw ApiException.of(MandiErrorCode.SALE_NOT_CONFIRMED);
        }
        Firm firm = firms.findFirm(firmId).orElseThrow(() -> ApiException.of(MandiErrorCode.FIRM_NOT_FOUND));
        Language language = c.language() != null ? c.language() : firm.getDefaultBillLanguage();
        PrintFormat format = c.format() != null ? c.format() : PrintFormat.A4;
        audit.printed(firmId, actor, PrintDocumentType.SALE_BILL, s.getId(), SaleDraftService.ENTITY, language, format);
    }
}
