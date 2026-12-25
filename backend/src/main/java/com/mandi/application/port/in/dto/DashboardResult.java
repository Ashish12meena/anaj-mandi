package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Today's figures (PRD 19.1). Each stays separate: money, stock, what farmers are owed and what clients
 * owe are never added together. What the member may not see is null (amounts, a day's totals), zero
 * (counts) or left out (lists).
 *
 * @param stock            what the godowns hold, per crop
 * @param notReceivedValue purchased, not yet received
 * @param accounts         active cash and bank accounts with today's balance
 * @param recent           the latest purchases, sales, farmer payments, client receipts and expenses, newest first
 */
public record DashboardResult(LocalDate today, Totals purchasesToday, Totals salesToday,
                              BigDecimal farmerPayables, BigDecimal farmerAdvances, BigDecimal clientReceivables,
                              BigDecimal clientAdvances, List<Stock> stock, BigDecimal notReceivedValue,
                              List<Account> accounts, BigDecimal totalMoney, long unpaidExpenseCount,
                              BigDecimal unpaidExpenses, long pendingDeductionCount, BigDecimal pendingDeductions,
                              List<Recent> recent) {

    public record Totals(long count, BigDecimal weightKg, BigDecimal amount) {
    }

    public record Stock(UUID cropId, String nameEn, String nameHi, BigDecimal quantityKg, BigDecimal value) {
    }

    public record Account(UUID id, String name, BigDecimal balance) {
    }

    /** @param partyId the farmer or client, null for an expense */
    public record Recent(Kind kind, UUID id, LocalDate date, String number, UUID partyId, String party, BigDecimal amount,
                         Instant at) {
    }

    public enum Kind { PURCHASE, SALE, FARMER_PAYMENT, CLIENT_RECEIPT, EXPENSE }
}
