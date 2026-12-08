package com.mandi.infrastructure.persistence;

import java.util.Map;

import org.springframework.stereotype.Component;

import tools.jackson.databind.json.JsonMapper;

import com.mandi.application.port.out.AuditEntry;
import com.mandi.application.port.out.AuditLogRepositoryPort;
import com.mandi.domain.entity.audit.AuditLog;
import com.mandi.domain.entity.audit.PrintLog;
import com.mandi.infrastructure.persistence.jpa.AuditLogCommandRepository;
import com.mandi.infrastructure.persistence.jpa.PrintLogCommandRepository;

@Component
class AuditLogRepositoryAdapter implements AuditLogRepositoryPort {

    private final AuditLogCommandRepository auditLog;
    private final PrintLogCommandRepository printLog;
    private final JsonMapper json;

    AuditLogRepositoryAdapter(AuditLogCommandRepository auditLog, PrintLogCommandRepository printLog, JsonMapper json) {
        this.auditLog = auditLog;
        this.printLog = printLog;
        this.json = json;
    }

    @Override
    public void appendPrint(PrintLog print) {
        printLog.save(print);
    }

    @Override
    public void append(AuditEntry entry) {
        AuditLog row = new AuditLog();
        row.setFirmId(entry.firmId());
        row.setUserId(entry.userId());
        row.setEntityType(entry.entityType());
        row.setEntityId(entry.entityId());
        row.setAction(entry.action());
        row.setBefore(toJson(entry.before()));
        row.setAfter(toJson(entry.after()));
        row.setReason(entry.reason());
        row.setAt(entry.at());
        auditLog.save(row);
    }

    private String toJson(Map<String, Object> values) {
        return values == null ? null : json.writeValueAsString(values);
    }
}
