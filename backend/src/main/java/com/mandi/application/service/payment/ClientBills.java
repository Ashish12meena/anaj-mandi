package com.mandi.application.service.payment;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.mandi.application.port.out.OpeningBalanceRepositoryPort;
import com.mandi.application.port.out.SaleRepositoryPort;
import com.mandi.domain.entity.opening.OpeningBalanceEntry;
import com.mandi.domain.entity.sales.Sale;
import com.mandi.domain.enums.PaymentTargetType;

/**
 * The bills a client receipt can settle (PRD 14.6, Data Model 7.8): what the client owed the firm
 * on the go-live date (an opening balance above zero) and confirmed sales, less what active
 * allocations already settle. Oldest first: opening balances, then sales by date, then id. The
 * twin of {@link FarmerBills}.
 */
@Component
class ClientBills {

    /** One bill still owed, with what is received on it so far. */
    record Bill(PaymentTargetType kind, long id, UUID publicId, String ref, LocalDate date, BigDecimal amount,
                BigDecimal paid, long clientId) {

        BigDecimal outstanding() {
            return amount.subtract(paid);
        }
    }

    static final Comparator<Bill> OLDEST_FIRST = Comparator
            .comparing((Bill b) -> b.kind() != PaymentTargetType.OPENING_BALANCE)
            .thenComparing(Bill::date)
            .thenComparing(Bill::id);

    private final SaleRepositoryPort sales;
    private final OpeningBalanceRepositoryPort openings;

    ClientBills(SaleRepositoryPort sales, OpeningBalanceRepositoryPort openings) {
        this.sales = sales;
        this.openings = openings;
    }

    /** Every open bill of this client, or of every client when {@code clientId} is null. */
    List<Bill> open(long firmId, Long clientId) {
        return bills(firmId, sales.findUnpaid(firmId, clientId), openings.findClientDues(firmId, clientId));
    }

    /**
     * This client's open bills, each row locked until the transaction ends, so what is due cannot
     * change before the receipt is applied (db/migration/V1_11__money.sql: the target, then the payment).
     */
    List<Bill> lockOpen(long firmId, long clientId) {
        List<OpeningBalanceEntry> dues = openings.lockClientDues(firmId, clientId);
        return bills(firmId, sales.lockUnpaid(firmId, clientId), dues);
    }

    private List<Bill> bills(long firmId, List<Sale> unpaid, List<OpeningBalanceEntry> dues) {
        Map<Long, BigDecimal> paidSales = sales.paidAmounts(firmId, unpaid.stream().map(Sale::getId).toList());
        Map<Long, BigDecimal> paidOpenings = openings.paidAmounts(firmId, dues.stream().map(OpeningBalanceEntry::getId).toList());
        List<Bill> bills = new ArrayList<>();
        for (OpeningBalanceEntry e : dues) {
            bills.add(new Bill(PaymentTargetType.OPENING_BALANCE, e.getId(), e.getPublicId(), null, e.getAsOfDate(),
                    e.getAmount(), paidOpenings.getOrDefault(e.getId(), BigDecimal.ZERO), e.getPartyId()));
        }
        for (Sale s : unpaid) {
            bills.add(new Bill(PaymentTargetType.SALE, s.getId(), s.getPublicId(), s.getSaleNo(), s.getSaleDate(),
                    s.getNetReceivable(), paidSales.getOrDefault(s.getId(), BigDecimal.ZERO), s.getClientId()));
        }
        return bills.stream().filter(b -> b.outstanding().signum() > 0).sorted(OLDEST_FIRST).toList();
    }
}
