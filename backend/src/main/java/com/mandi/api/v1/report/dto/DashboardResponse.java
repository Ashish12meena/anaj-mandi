package com.mandi.api.v1.report.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.application.port.in.dto.DashboardResult;
import com.mandi.domain.enums.MembershipRole;

/** Today's figures (PRD 19.1), each separate. */
public record DashboardResponse(MembershipRole myRole, LocalDate today, Totals purchasesToday, Totals salesToday,
                                String farmerPayables, String farmerAdvances, String clientReceivables, String clientAdvances,
                                List<Stock> stock, String notReceivedValue, List<Account> accounts, String totalMoney,
                                long unpaidExpenseCount, String unpaidExpenses, long pendingDeductionCount,
                                String pendingDeductions, List<Recent> recent) {

    public record Totals(long count, String weightKg, String amount) {
    }

    public record Stock(UUID cropId, String nameEn, String nameHi, String quantityKg, String value) {
    }

    public record Account(UUID id, String name, String balance) {
    }

    public record Recent(DashboardResult.Kind kind, UUID id, LocalDate date, String number, UUID partyId, String party,
                         String amount) {
    }
}
