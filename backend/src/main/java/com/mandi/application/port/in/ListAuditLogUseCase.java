package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.AuditLogQuery;
import com.mandi.application.port.in.dto.AuditLogResult;

/** One page of the firm's audit log, newest first, filtered (guideline 8.22, PRD 20.1). Owner only. */
public interface ListAuditLogUseCase {

    AuditLogResult list(AuditLogQuery q);
}
