package com.mandi.domain.entity.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;
import java.util.UUID;

import com.mandi.domain.entity.base.BaseEntity;

/**
 * A file attached to a record (PRD 20.1).
 *
 * <p>Table {@code attachments} - db/migration/V1_13__audit.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "attachments")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class Attachment extends BaseEntity {

    @ToString.Include
    @Setter(AccessLevel.NONE)
    @Column(name = "public_id", nullable = false, updatable = false)
    private UUID publicId = UUID.randomUUID();

    @Column(name = "firm_id", nullable = false)
    private Long firmId;

    @Column(name = "entity_type", nullable = false)
    private String entityType;

    @Column(name = "entity_id", nullable = false)
    private Long entityId;

    @Column(name = "file_key", nullable = false)
    private String fileKey;

    @Column(name = "file_name", nullable = false)
    private String fileName;

    @Column(name = "mime_type", nullable = false)
    private String mimeType;

    @Column(name = "size_bytes", nullable = false)
    private Long sizeBytes;

    @Column(name = "uploaded_by", nullable = false)
    private Long uploadedBy;

    @Column(name = "uploaded_at", nullable = false)
    private Instant uploadedAt;

    @PrePersist
    protected void onCreateAttachment() {
        Instant now = Instant.now();
        if (uploadedAt == null) {
            uploadedAt = now;
        }
    }
}
