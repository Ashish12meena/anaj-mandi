package com.mandi.domain.enums;

/**
 * What a person did, as Settings → Activity counts it (docs/permissions-plan.md, "Activity per user").
 * Every audit log entry of a firm is exactly one of these, so a person's counts add up to all their
 * entries. The rule is one SQL expression in {@code AuditLogRepositoryAdapter}, used for the counts and
 * for the audit log's filter: a number always opens as many entries as it says.
 */
public enum AuditActivity {
    PURCHASE_DRAFTED,
    PURCHASE_CONFIRMED,
    SALE_DRAFTED,
    SALE_CONFIRMED,
    /** Grain of a purchase received into a godown. */
    STOCK_RECEIVED,
    STOCK_TRANSFERRED,
    /** Weight adjustments and bag count corrections. */
    STOCK_ADJUSTED,
    FARMER_PAID,
    CLIENT_RECEIVED,
    EXPENSE_RECORDED,
    /** Transfers between the firm's own accounts, and owner money. */
    MONEY_MOVED,
    DEDUCTION_REQUESTED,
    /** Approved or rejected. */
    DEDUCTION_DECIDED,
    /** Anything cancelled, whatever kind of record. */
    CANCELLED,
    /** A calculated charge changed or removed by hand. */
    CHARGE_OVERRIDDEN,
    PRINTED,
    EXPORTED,
    /** Farmers and clients added or changed. */
    PARTY_CHANGED,
    /** Settings, opening balances, accounts, lock date, people and roles. */
    SETTINGS_CHANGED,
    /** The rest: drafts changed or deleted, details corrected, expenses marked paid. */
    OTHER
}
