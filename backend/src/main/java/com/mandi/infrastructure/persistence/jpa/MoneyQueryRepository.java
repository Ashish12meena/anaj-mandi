package com.mandi.infrastructure.persistence.jpa;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.mandi.domain.entity.money.Expense;
import com.mandi.domain.entity.money.Payment;
import com.mandi.domain.entity.money.PaymentAllocation;
import com.mandi.domain.enums.AllocationStatus;
import com.mandi.domain.enums.ExpensePaymentStatus;
import com.mandi.domain.enums.PaymentKind;
import com.mandi.domain.enums.PaymentMode;
import com.mandi.domain.enums.RecordStatus;

/** Reads from {@code expenses}, {@code payments} and {@code payment_allocations}. */
public interface MoneyQueryRepository extends Repository<Expense, Long> {

    /**
     * The expense register's filters: from and to are always given; the others are skipped when null.
     * {@code :search} is a lower-case LIKE pattern.
     */
    String EXPENSE_FILTER = """
            from Expense e
              left join Payment p on p.id = e.paymentId and p.firmId = e.firmId
              left join Purchase pu on pu.id = e.purchaseId and pu.firmId = e.firmId
              left join Sale sa on sa.id = e.saleId and sa.firmId = e.firmId
            where e.firmId = :firmId
              and e.expenseDate >= :from and e.expenseDate <= :to
              and (:categoryId is null or e.expenseCategoryId = :categoryId)
              and (:accountId is null or p.moneyAccountId = :accountId)
              and (:paymentStatus is null or e.paymentStatus = :paymentStatus)
              and (:status is null or e.status = :status)
              and (:search is null or lower(e.payeeName) like :search or lower(e.description) like :search
                   or lower(e.voucherNo) like :search or lower(pu.purchaseNo) like :search or lower(sa.saleNo) like :search)
            """;

    @Query("select e from Expense e where e.firmId = :firmId and e.purchaseId = :purchaseId"
            + " and e.purchaseChargeLineId is not null order by e.id")
    List<Expense> findByPurchase(@Param("firmId") Long firmId, @Param("purchaseId") Long purchaseId);

    @Query("select e from Expense e where e.firmId = :firmId and e.saleId = :saleId"
            + " and e.saleChargeLineId is not null order by e.id")
    List<Expense> findBySale(@Param("firmId") Long firmId, @Param("saleId") Long saleId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Expense e where e.firmId = :firmId and e.purchaseId = :purchaseId"
            + " and e.purchaseChargeLineId is not null order by e.id")
    List<Expense> lockByPurchase(@Param("firmId") Long firmId, @Param("purchaseId") Long purchaseId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Expense e where e.firmId = :firmId and e.saleId = :saleId"
            + " and e.saleChargeLineId is not null order by e.id")
    List<Expense> lockBySale(@Param("firmId") Long firmId, @Param("saleId") Long saleId);

    @Query("select e from Expense e where e.firmId = :firmId and e.publicId = :publicId")
    Optional<Expense> findExpense(@Param("firmId") Long firmId, @Param("publicId") UUID publicId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Expense e where e.firmId = :firmId and e.publicId = :publicId")
    Optional<Expense> lockExpense(@Param("firmId") Long firmId, @Param("publicId") UUID publicId);

    /** The expense register, newest first, then by id so rows never swap between pages. */
    @Query(value = "select e " + EXPENSE_FILTER + " order by e.expenseDate desc, e.id desc",
            countQuery = "select count(e) " + EXPENSE_FILTER)
    Page<Expense> searchExpenses(@Param("firmId") Long firmId, @Param("from") LocalDate from, @Param("to") LocalDate to,
                                 @Param("categoryId") Long categoryId, @Param("accountId") Long accountId,
                                 @Param("paymentStatus") ExpensePaymentStatus paymentStatus,
                                 @Param("status") RecordStatus status, @Param("search") String search, Pageable page);

    /** Total (null when none) of the matching expenses that are active and, when {@code onlyPayment} is given, in that payment status. */
    @Query("select sum(e.amount) " + EXPENSE_FILTER
            + " and e.status = :active and (:onlyPayment is null or e.paymentStatus = :onlyPayment)")
    BigDecimal sumExpenses(@Param("firmId") Long firmId, @Param("from") LocalDate from, @Param("to") LocalDate to,
                           @Param("categoryId") Long categoryId, @Param("accountId") Long accountId,
                           @Param("paymentStatus") ExpensePaymentStatus paymentStatus,
                           @Param("status") RecordStatus status, @Param("search") String search,
                           @Param("active") RecordStatus active, @Param("onlyPayment") ExpensePaymentStatus onlyPayment);

    @Query("select count(e) " + EXPENSE_FILTER + " and e.status = :active and e.paymentStatus = :onlyPayment")
    long countExpenses(@Param("firmId") Long firmId, @Param("from") LocalDate from, @Param("to") LocalDate to,
                       @Param("categoryId") Long categoryId, @Param("accountId") Long accountId,
                       @Param("paymentStatus") ExpensePaymentStatus paymentStatus,
                       @Param("status") RecordStatus status, @Param("search") String search,
                       @Param("active") RecordStatus active, @Param("onlyPayment") ExpensePaymentStatus onlyPayment);

    @Query("select e from Expense e where e.firmId = :firmId and e.id in :ids")
    List<Expense> findExpensesById(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids);

    @Query("select e from Expense e where e.firmId = :firmId and e.paymentId in :ids")
    List<Expense> findExpensesPaidBy(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids);

    @Query("select p from Payment p where p.firmId = :firmId and p.id in :ids")
    List<Payment> findPayments(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select p from Payment p
            where p.firmId = :firmId and p.partyId = :partyId and p.kind = :kind and p.status = :active
            order by p.paymentDate, p.id""")
    List<Payment> lockPartyPayments(@Param("firmId") Long firmId, @Param("partyId") Long partyId,
                                    @Param("kind") PaymentKind kind, @Param("active") RecordStatus active);

    @Query("""
            select a.paymentId, sum(a.amount) from PaymentAllocation a
            where a.firmId = :firmId and a.paymentId in :ids and a.status = :active
            group by a.paymentId""")
    List<Object[]> allocatedAmounts(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids,
                                    @Param("active") AllocationStatus active);

    @Query("select p from Payment p where p.firmId = :firmId and p.kind = :kind and p.publicId = :publicId")
    Optional<Payment> findPayment(@Param("firmId") Long firmId, @Param("kind") PaymentKind kind,
                                  @Param("publicId") UUID publicId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.firmId = :firmId and p.kind = :kind and p.publicId = :publicId")
    Optional<Payment> lockPayment(@Param("firmId") Long firmId, @Param("kind") PaymentKind kind,
                                  @Param("publicId") UUID publicId);

    /** A payment register, newest first, then by id so rows never swap between pages. */
    @Query(value = """
            select p from Payment p left join Party f on f.id = p.partyId and f.firmId = p.firmId
            where p.firmId = :firmId and p.kind = :kind
              and (cast(:from as LocalDate) is null or p.paymentDate >= :from)
              and (cast(:to as LocalDate) is null or p.paymentDate <= :to)
              and (:partyId is null or p.partyId = :partyId)
              and (:accountId is null or p.moneyAccountId = :accountId)
              and (:mode is null or p.mode = :mode)
              and (:status is null or p.status = :status)
              and (:search is null or lower(f.name) like :search or lower(p.voucherNo) like :search)
            order by p.paymentDate desc, p.id desc""",
            countQuery = """
            select count(p) from Payment p left join Party f on f.id = p.partyId and f.firmId = p.firmId
            where p.firmId = :firmId and p.kind = :kind
              and (cast(:from as LocalDate) is null or p.paymentDate >= :from)
              and (cast(:to as LocalDate) is null or p.paymentDate <= :to)
              and (:partyId is null or p.partyId = :partyId)
              and (:accountId is null or p.moneyAccountId = :accountId)
              and (:mode is null or p.mode = :mode)
              and (:status is null or p.status = :status)
              and (:search is null or lower(f.name) like :search or lower(p.voucherNo) like :search)""")
    Page<Payment> searchPayments(@Param("firmId") Long firmId, @Param("kind") PaymentKind kind,
                                 @Param("from") LocalDate from, @Param("to") LocalDate to,
                                 @Param("partyId") Long partyId, @Param("accountId") Long accountId,
                                 @Param("mode") PaymentMode mode, @Param("status") RecordStatus status,
                                 @Param("search") String search, Pageable page);

    @Query("""
            select sum(p.amount) from Payment p left join Party f on f.id = p.partyId and f.firmId = p.firmId
            where p.firmId = :firmId and p.kind = :kind
              and (cast(:from as LocalDate) is null or p.paymentDate >= :from)
              and (cast(:to as LocalDate) is null or p.paymentDate <= :to)
              and (:partyId is null or p.partyId = :partyId)
              and (:accountId is null or p.moneyAccountId = :accountId)
              and (:mode is null or p.mode = :mode)
              and (:status is null or p.status = :status)
              and (:search is null or lower(f.name) like :search or lower(p.voucherNo) like :search)
              and p.status = :active""")
    BigDecimal sumPayments(@Param("firmId") Long firmId, @Param("kind") PaymentKind kind,
                           @Param("from") LocalDate from, @Param("to") LocalDate to,
                           @Param("partyId") Long partyId, @Param("accountId") Long accountId,
                           @Param("mode") PaymentMode mode, @Param("status") RecordStatus status,
                           @Param("search") String search, @Param("active") RecordStatus active);

    @Query("select a from PaymentAllocation a where a.firmId = :firmId and a.paymentId in :ids order by a.id")
    List<PaymentAllocation> findAllocations(@Param("firmId") Long firmId, @Param("ids") Collection<Long> ids);
}
