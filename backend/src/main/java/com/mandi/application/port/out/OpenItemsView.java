package com.mandi.application.port.out;

/**
 * Open items of a period (PRD 20.4 "Closing a financial year").
 *
 * @param drafts             purchases and sales still in draft
 * @param pendingDeductions  additional deduction requests waiting for a decision
 * @param awaitingStock      confirmed purchases not yet fully received
 */
public record OpenItemsView(long drafts, long pendingDeductions, long awaitingStock) {
}
