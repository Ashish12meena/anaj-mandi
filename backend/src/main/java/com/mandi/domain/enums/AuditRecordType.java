package com.mandi.domain.enums;

/**
 * The kind of record an audit log entry is about, as the Audit Log screen groups them (guideline
 * 8.22, PRD 20.1). Several {@code audit_log.entity_type} values fall in one group, e.g. a purchase
 * and the stock received for it are both {@link #PURCHASE}. The grouping is in
 * {@code AuditLogRepositoryAdapter} (one SQL expression, so the filter and the rows always agree).
 */
public enum AuditRecordType {
    PURCHASE,
    SALE,
    FARMER_PAYMENT,
    CLIENT_RECEIPT,
    DEDUCTION,
    EXPENSE,
    STOCK,
    CASH_BANK,
    OPENING_BALANCE,
    PARTY,
    SETTINGS,
    USER,
    LOCK,
    /** A register, report or statement taken out as a file. */
    EXPORT,
    /** An entity type written after this list was made: shown, never lost. */
    OTHER
}
