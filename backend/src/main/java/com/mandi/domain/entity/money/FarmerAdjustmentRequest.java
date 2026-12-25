package com.mandi.domain.entity.money;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.PrePersist;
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
import com.mandi.domain.enums.AdjustmentRequestStatus;

/**
 * An additional deduction from a farmer, approved by the owner (PRD 12.4-12.6).
 *
 * <p>Table {@code farmer_adjustment_requests} - db/migration/V1_11__money.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 *
 * <p>The request's own fields are set when it is made. Its status and everything about the
 * decision change only through {@link #approve}, {@link #reject} and {@link #cancel}: pending ->
 * approved or rejected; approved -> cancelled (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "farmer_adjustment_requests")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class FarmerAdjustmentRequest extends AuditableEntity {

    @ToString.Include
    @Setter(AccessLevel.NONE)
    @Column(name = "public_id", nullable = false, updatable = false)
    private UUID publicId = UUID.randomUUID();

    @Column(name = "firm_id", nullable = false)
    private Long firmId;

    @Column(name = "farmer_id", nullable = false)
    private Long farmerId;

    @Column(name = "purchase_id")
    private Long purchaseId;

    @Column(name = "request_date", nullable = false)
    private LocalDate requestDate;

    @Column(name = "amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(name = "reason", nullable = false)
    private String reason;

    @Setter(AccessLevel.NONE)
    @Convert(converter = AdjustmentRequestStatus.JpaConverter.class)
    @Column(name = "status", nullable = false)
    private AdjustmentRequestStatus status = AdjustmentRequestStatus.PENDING;

    @Column(name = "requested_by", nullable = false)
    private Long requestedBy;

    @Column(name = "requested_at", nullable = false)
    private Instant requestedAt;

    @Setter(AccessLevel.NONE)
    @Column(name = "decided_by")
    private Long decidedBy;

    @Setter(AccessLevel.NONE)
    @Column(name = "decided_at")
    private Instant decidedAt;

    @Setter(AccessLevel.NONE)
    @Column(name = "decision_note")
    private String decisionNote;

    @Setter(AccessLevel.NONE)
    @Column(name = "effective_date")
    private LocalDate effectiveDate;

    @Setter(AccessLevel.NONE)
    @Column(name = "journal_entry_id")
    private Long journalEntryId;

    @Setter(AccessLevel.NONE)
    @Column(name = "cancelled_by")
    private Long cancelledBy;

    @Setter(AccessLevel.NONE)
    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Setter(AccessLevel.NONE)
    @Column(name = "cancel_reason")
    private String cancelReason;

    public boolean isPending() {
        return status == AdjustmentRequestStatus.PENDING;
    }

    public boolean isApproved() {
        return status == AdjustmentRequestStatus.APPROVED;
    }

    /**
     * Pending -> approved (PRD 12.6): the deduction is posted on {@code effectiveDate} by the entry
     * {@code journalEntryId}.
     */
    public void approve(Long userId, Instant at, LocalDate effectiveDate, long journalEntryId, String note) {
        requireStatus(AdjustmentRequestStatus.PENDING);
        if (userId == null || at == null || effectiveDate == null) {
            throw new IllegalArgumentException("An approval has a user, a time and an effective date");
        }
        if (effectiveDate.isBefore(requestDate)) {
            throw new IllegalArgumentException("Effective " + effectiveDate + " is before the request date " + requestDate);
        }
        this.decidedBy = userId;
        this.decidedAt = at;
        this.decisionNote = note;
        this.effectiveDate = effectiveDate;
        this.journalEntryId = journalEntryId;
        this.status = AdjustmentRequestStatus.APPROVED;
        setUpdatedBy(userId);
    }

    /** Pending -> rejected (PRD 12.6): nothing changes; the request is kept. */
    public void reject(Long userId, Instant at, String note) {
        requireStatus(AdjustmentRequestStatus.PENDING);
        if (userId == null || at == null) {
            throw new IllegalArgumentException("A rejection has a user and a time");
        }
        this.decidedBy = userId;
        this.decidedAt = at;
        this.decisionNote = note;
        this.status = AdjustmentRequestStatus.REJECTED;
        setUpdatedBy(userId);
    }

    /** Approved -> cancelled (PRD 12.6, 20.3): the record stays, with who, when and why. */
    public void cancel(Long userId, Instant at, String reason) {
        requireStatus(AdjustmentRequestStatus.APPROVED);
        if (userId == null || at == null || reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("A cancellation has a user, a time and a reason");
        }
        this.cancelledBy = userId;
        this.cancelledAt = at;
        this.cancelReason = reason;
        this.status = AdjustmentRequestStatus.CANCELLED;
        setUpdatedBy(userId);
    }

    private void requireStatus(AdjustmentRequestStatus expected) {
        if (status != expected) {
            throw new IllegalStateException("This deduction is " + status + ", not " + expected);
        }
    }

    @PrePersist
    protected void onCreateFarmerAdjustmentRequest() {
        Instant now = Instant.now();
        if (requestedAt == null) {
            requestedAt = now;
        }
    }
}
