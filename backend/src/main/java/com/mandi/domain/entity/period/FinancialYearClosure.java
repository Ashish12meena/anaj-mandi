package com.mandi.domain.entity.period;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;

import com.mandi.domain.entity.base.BaseEntity;

/**
 * A closed financial year of a firm (PRD 20.4).
 *
 * <p>Table {@code financial_year_closures} - db/migration/V1_12__period.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "financial_year_closures")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class FinancialYearClosure extends BaseEntity {

    @Column(name = "firm_id", nullable = false)
    private Long firmId;

    @Column(name = "financial_year", nullable = false)
    private String financialYear;

    @Column(name = "closed_by", nullable = false)
    private Long closedBy;

    @Column(name = "closed_at", nullable = false)
    private Instant closedAt;

    @Column(name = "changed_after_close", nullable = false)
    private boolean changedAfterClose = false;

    @PrePersist
    protected void onCreateFinancialYearClosure() {
        Instant now = Instant.now();
        if (closedAt == null) {
            closedAt = now;
        }
    }
}
