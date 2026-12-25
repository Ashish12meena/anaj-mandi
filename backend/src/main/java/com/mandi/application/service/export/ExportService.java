package com.mandi.application.service.export;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.RecordExportUseCase;
import com.mandi.application.port.in.dto.RecordExportCommand;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.application.service.purchase.PurchaseFields;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.Permission;

/**
 * Every export is recorded (docs/boli-parchi-and-export-plan.md): the files are made in the browser from
 * figures the person may see, and the screen calls this first; no file is made when it fails.
 */
@Service
class ExportService implements RecordExportUseCase {

    static final String ENTITY = "export";

    private final FirmAccess access;
    private final AuditRecorder audit;

    ExportService(FirmAccess access, AuditRecorder audit) {
        this.access = access;
        this.audit = audit;
    }

    @Override
    @Transactional
    public void record(RecordExportCommand c) {
        access.require(c.firmId(), c.actorUserId(), Permission.REPORT_EXPORT);
        List<FieldViolation> problems = new ArrayList<>();
        if (c.report() == null) {
            problems.add(new FieldViolation("report", FieldErrorCode.REQUIRED, "Say which report is exported."));
        }
        if (c.format() == null) {
            problems.add(new FieldViolation("format", FieldErrorCode.REQUIRED, "Choose the kind of file."));
        }
        if (c.rows() == null || c.rows() < 0) {
            problems.add(new FieldViolation("rows", FieldErrorCode.REQUIRED, "Send how many rows the file has."));
        }
        String name = PurchaseFields.text(problems, "name", c.name(), false);
        PurchaseFields.throwIfAny(problems);
        ExportRows.check(c.rows());

        Map<String, Object> after = new LinkedHashMap<>();
        after.put("report", c.report().name().toLowerCase());
        if (name != null) {
            after.put("name", name);
        }
        if (c.from() != null) {
            after.put("dateFrom", c.from().toString());
        }
        if (c.to() != null) {
            after.put("dateTo", c.to().toString());
        }
        after.put("fileType", c.format().name().toLowerCase());
        after.put("rows", c.rows());
        audit.record(c.firmId(), c.actorUserId(), ENTITY, null, AuditAction.EXPORT, null, after, null);
    }
}
