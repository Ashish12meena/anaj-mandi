package com.mandi.domain.entity.firm;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import com.mandi.domain.entity.base.AuditableEntity;
import com.mandi.domain.enums.DocumentType;

/**
 * Next bill/voucher number per firm, document type and financial year (PRD 18).
 *
 * <p>Table {@code document_sequences} - db/migration/V1_02__firm.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "document_sequences")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class DocumentSequence extends AuditableEntity {

    @Column(name = "firm_id", nullable = false)
    private Long firmId;

    @Convert(converter = DocumentType.JpaConverter.class)
    @Column(name = "doc_type", nullable = false)
    private DocumentType docType;

    @Column(name = "financial_year", nullable = false)
    private String financialYear;

    @Column(name = "prefix", nullable = false)
    private String prefix;

    @Column(name = "next_number", nullable = false)
    private Integer nextNumber = 1;

}
