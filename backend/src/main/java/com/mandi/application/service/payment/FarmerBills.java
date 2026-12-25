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
import com.mandi.application.port.out.PurchaseRepositoryPort;
import com.mandi.domain.entity.opening.OpeningBalanceEntry;
import com.mandi.domain.entity.purchase.Purchase;
import com.mandi.domain.enums.PaymentTargetType;

/**
 * The bills a farmer payment can settle (PRD 12.3, Data Model 7.8): what the firm owed the farmer
 * on the go-live date (an opening balance above zero) and confirmed purchases, less what active
 * allocations and, for a purchase, approved deductions linked to it already settle. Oldest first: opening balances, then purchases by date, then id.
 */
@Component
class FarmerBills {

    /** One bill still owed, with what is paid on it so far. */
    record Bill(PaymentTargetType kind, long id, UUID publicId, String ref, String lotRef, LocalDate date, BigDecimal amount,
                BigDecimal paid, long farmerId) {

        BigDecimal outstanding() {
            return amount.subtract(paid);
        }
    }

    static final Comparator<Bill> OLDEST_FIRST = Comparator
            .comparing((Bill b) -> b.kind() != PaymentTargetType.OPENING_BALANCE)
            .thenComparing(Bill::date)
            .thenComparing(Bill::id);

    private final PurchaseRepositoryPort purchases;
    private final OpeningBalanceRepositoryPort openings;

    FarmerBills(PurchaseRepositoryPort purchases, OpeningBalanceRepositoryPort openings) {
        this.purchases = purchases;
        this.openings = openings;
    }

    /** Every open bill of this farmer, or of every farmer when {@code farmerId} is null. */
    List<Bill> open(long firmId, Long farmerId) {
        return bills(firmId, purchases.findUnpaid(firmId, farmerId), openings.findFarmerDues(firmId, farmerId));
    }

    /**
     * This farmer's open bills, each row locked until the transaction ends, so what is due cannot
     * change before the payment is applied (db/migration/V1_11__money.sql: the target, then the payment).
     */
    List<Bill> lockOpen(long firmId, long farmerId) {
        List<OpeningBalanceEntry> dues = openings.lockFarmerDues(firmId, farmerId);
        return bills(firmId, purchases.lockUnpaid(firmId, farmerId), dues);
    }

    private List<Bill> bills(long firmId, List<Purchase> unpaid, List<OpeningBalanceEntry> dues) {
        Map<Long, BigDecimal> paidPurchases = purchases.settledAmounts(firmId, unpaid.stream().map(Purchase::getId).toList());
        Map<Long, BigDecimal> paidOpenings = openings.paidAmounts(firmId, dues.stream().map(OpeningBalanceEntry::getId).toList());
        List<Bill> bills = new ArrayList<>();
        for (OpeningBalanceEntry e : dues) {
            bills.add(new Bill(PaymentTargetType.OPENING_BALANCE, e.getId(), e.getPublicId(), null, null, e.getAsOfDate(),
                    e.getAmount(), paidOpenings.getOrDefault(e.getId(), BigDecimal.ZERO), e.getPartyId()));
        }
        for (Purchase p : unpaid) {
            bills.add(new Bill(PaymentTargetType.PURCHASE, p.getId(), p.getPublicId(), p.getPurchaseNo(),
                    p.getLotRef(), p.getPurchaseDate(), p.getNetPayable(), paidPurchases.getOrDefault(p.getId(), BigDecimal.ZERO),
                    p.getFarmerId()));
        }
        return bills.stream().filter(b -> b.outstanding().signum() > 0).sorted(OLDEST_FIRST).toList();
    }
}
