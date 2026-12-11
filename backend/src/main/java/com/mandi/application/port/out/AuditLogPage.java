package com.mandi.application.port.out;

import java.util.List;

/** One page of the audit log, newest first, and how many entries match in all. */
public record AuditLogPage(List<AuditLogRow> items, long total) {
}
