package com.mandi.infrastructure.persistence.jpa;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.mandi.domain.entity.ledger.JournalLine;
import com.mandi.domain.entity.money.Expense;
import com.mandi.domain.entity.money.Payment;
import com.mandi.domain.entity.purchase.Purchase;
import com.mandi.domain.entity.sales.Sale;
import com.mandi.domain.enums.DocumentStatus;
import com.mandi.domain.enums.ExpensePaymentStatus;
import com.mandi.domain.enums.PaymentKind;
import com.mandi.domain.enums.RecordStatus;

/** Totals across the firm's records for reports, the financial overview and the dashboard. */
public interface ReportQueryRepository extends Repository<JournalLine, Long> {

    @Query("""
            select l.ledgerAccountId, l.partyId, sum(l.debit), sum(l.credit) from JournalLine l join l.journalEntry e
            where l.firmId = :firmId and e.entryDate >= :from and e.entryDate <= :to
            group by l.ledgerAccountId, l.partyId""")
    List<Object[]> accountTotals(@Param("firmId") Long firmId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
            select count(p), sum(p.netWeightKg), sum(p.netPayable) from Purchase p
            where p.firmId = :firmId and p.status = :confirmed and p.purchaseDate between :from and :to""")
    List<Object[]> purchaseTotals(@Param("firmId") Long firmId, @Param("confirmed") DocumentStatus confirmed,
                                  @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
            select count(s), sum(s.quantityKg), sum(s.netReceivable) from Sale s
            where s.firmId = :firmId and s.status = :confirmed and s.saleDate between :from and :to""")
    List<Object[]> saleTotals(@Param("firmId") Long firmId, @Param("confirmed") DocumentStatus confirmed,
                              @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
            select s from Sale s where s.firmId = :firmId and s.status = :confirmed and s.saleDate between :from and :to
            order by s.saleDate, s.id""")
    List<Sale> confirmedSales(@Param("firmId") Long firmId, @Param("confirmed") DocumentStatus confirmed,
                              @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
            select l.chargeRuleId, l.nameEn, l.nameHi, l.treatment, count(l), sum(l.finalAmount)
            from PurchaseChargeLine l join l.purchase p
            where l.firmId = :firmId and l.isRemoved = false and p.status = :confirmed and p.purchaseDate between :from and :to
            group by l.chargeRuleId, l.nameEn, l.nameHi, l.treatment""")
    List<Object[]> purchaseCharges(@Param("firmId") Long firmId, @Param("confirmed") DocumentStatus confirmed,
                                   @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
            select l.chargeRuleId, l.nameEn, l.nameHi, l.treatment, count(l), sum(l.finalAmount)
            from SaleChargeLine l join l.sale s
            where l.firmId = :firmId and l.isRemoved = false and s.status = :confirmed and s.saleDate between :from and :to
            group by l.chargeRuleId, l.nameEn, l.nameHi, l.treatment""")
    List<Object[]> saleCharges(@Param("firmId") Long firmId, @Param("confirmed") DocumentStatus confirmed,
                               @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
            select e.expenseCategoryId, count(e),
                   sum(case when e.paymentStatus = :paid then e.amount else cast(0 as BigDecimal) end),
                   sum(case when e.paymentStatus = :paid then cast(0 as BigDecimal) else e.amount end),
                   sum(case when e.purchaseChargeLineId is not null or e.saleChargeLineId is not null then e.amount else cast(0 as BigDecimal) end)
            from Expense e
            where e.firmId = :firmId and e.status = :active and e.expenseDate between :from and :to
            group by e.expenseCategoryId""")
    List<Object[]> expenseTotals(@Param("firmId") Long firmId, @Param("active") RecordStatus active,
                                 @Param("paid") ExpensePaymentStatus paid, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select p from Purchase p where p.firmId = :firmId and p.status = :confirmed order by p.confirmedAt desc, p.id desc")
    List<Purchase> latestPurchases(@Param("firmId") Long firmId, @Param("confirmed") DocumentStatus confirmed, Pageable page);

    @Query("select s from Sale s where s.firmId = :firmId and s.status = :confirmed order by s.confirmedAt desc, s.id desc")
    List<Sale> latestSales(@Param("firmId") Long firmId, @Param("confirmed") DocumentStatus confirmed, Pageable page);

    @Query("""
            select p from Payment p where p.firmId = :firmId and p.status = :active and p.kind in :kinds
            order by p.createdAt desc, p.id desc""")
    List<Payment> latestPayments(@Param("firmId") Long firmId, @Param("active") RecordStatus active,
                                 @Param("kinds") List<PaymentKind> kinds, Pageable page);

    @Query("""
            select e from Expense e where e.firmId = :firmId and e.status = :active
              and e.purchaseChargeLineId is null and e.saleChargeLineId is null
            order by e.createdAt desc, e.id desc""")
    List<Expense> latestExpenses(@Param("firmId") Long firmId, @Param("active") RecordStatus active, Pageable page);
}
