package com.mandi.application.port.in.dto;

import java.util.UUID;

/**
 * Where an audit log entry's record is seen in the app.
 *
 * @param page   which screen: purchase, sale, farmer, client, farmer_deductions, farmer_payments,
 *               client_receipts, expenses, cash_bank, stock_movements, opening_balances, godowns, crops,
 *               mandis, firm_settings, lock_date, users
 * @param id     the record to open, for a page that shows one record
 * @param search what to search the page's list for (a voucher number)
 */
public record AuditLinkResult(String page, UUID id, String search) {
}
