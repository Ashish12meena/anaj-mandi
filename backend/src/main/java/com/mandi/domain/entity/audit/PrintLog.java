package com.mandi.domain.entity.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;

import com.mandi.domain.entity.base.BaseEntity;
import com.mandi.domain.enums.Language;
import com.mandi.domain.enums.PrintDocumentType;
import com.mandi.domain.enums.PrintFormat;

/**
 * Every bill / statement printed. Append-only (PRD 10.3).
 *
 * <p>Table {@code print_log} - db/migration/V1_13__audit.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "print_log")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class PrintLog extends BaseEntity {

    @Column(name = "firm_id", nullable = false)
    private Long firmId;

    @Convert(converter = PrintDocumentType.JpaConverter.class)
    @Column(name = "document_type", nullable = false)
    private PrintDocumentType documentType;

    @Column(name = "document_id")
    private Long documentId;

    @Convert(converter = Language.JpaConverter.class)
    @Column(name = "language", nullable = false)
    private Language language;

    @Convert(converter = PrintFormat.JpaConverter.class)
    @Column(name = "format", nullable = false)
    private PrintFormat format;

    @Column(name = "printed_by", nullable = false)
    private Long printedBy;

    @Column(name = "printed_at", nullable = false)
    private Instant printedAt;

    @PrePersist
    protected void onCreatePrintLog() {
        Instant now = Instant.now();
        if (printedAt == null) {
            printedAt = now;
        }
    }
}
