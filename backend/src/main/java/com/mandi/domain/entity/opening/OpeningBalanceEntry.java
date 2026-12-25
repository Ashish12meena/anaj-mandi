package com.mandi.domain.entity.opening;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.entity.base.AuditableEntity;
import com.mandi.domain.enums.OpeningEntryType;
import com.mandi.domain.enums.RecordStatus;

/**
 * An opening balance on the go-live date (PRD 16).
 *
 * <p>Table {@code opening_balance_entries} - db/migration/V1_10__opening.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "opening_balance_entries")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class OpeningBalanceEntry extends AuditableEntity {

    @ToString.Include
    @Setter(AccessLevel.NONE)
    @Column(name = "public_id", nullable = false, updatable = false)
    private UUID publicId = UUID.randomUUID();

    @Column(name = "firm_id", nullable = false)
    private Long firmId;

    @Column(name = "as_of_date", nullable = false)
    private LocalDate asOfDate;

    @Convert(converter = OpeningEntryType.JpaConverter.class)
    @Column(name = "entry_type", nullable = false)
    private OpeningEntryType entryType;

    @Column(name = "money_account_id")
    private Long moneyAccountId;

    @Column(name = "party_id")
    private Long partyId;

    @Column(name = "godown_id")
    private Long godownId;

    @Column(name = "crop_id")
    private Long cropId;

    @Column(name = "expense_category_id")
    private Long expenseCategoryId;

    @Column(name = "amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(name = "quantity_kg", precision = 14, scale = 3)
    private BigDecimal quantityKg;

    @Column(name = "bag_count")
    private Integer bagCount;

    @Column(name = "cost_per_kg", precision = 18, scale = 6)
    private BigDecimal costPerKg;

    @Column(name = "payee_name")
    private String payeeName;

    @Column(name = "notes")
    private String notes;

    @Convert(converter = RecordStatus.JpaConverter.class)
    @Column(name = "status", nullable = false)
    private RecordStatus status = RecordStatus.ACTIVE;

    @Column(name = "cancelled_by")
    private Long cancelledBy;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancel_reason")
    private String cancelReason;

}
