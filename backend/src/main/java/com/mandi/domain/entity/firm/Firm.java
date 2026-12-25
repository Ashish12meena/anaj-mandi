package com.mandi.domain.entity.firm;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.entity.base.AuditableEntity;
import com.mandi.domain.enums.Language;
import com.mandi.domain.enums.StockReceiptMode;

/**
 * A trading firm: the tenant. Every firm-owned row carries its firm_id (PRD 4.2-4.3).
 *
 * <p>Table {@code firms} - db/migration/V1_02__firm.sql. The database enforces that file's
 * constraints; the rules in its "Backend must enforce" header belong to the use cases.
 * Setters are open for now: when this table's feature is built, fields that must not
 * change after confirmation lose their setters in favour of business methods
 * (docs/architecture.md section 4.4).
 */
@Entity
@Table(name = "firms")
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true, callSuper = true)
public class Firm extends AuditableEntity {

    @ToString.Include
    @Setter(AccessLevel.NONE)
    @Column(name = "public_id", nullable = false, updatable = false)
    private UUID publicId = UUID.randomUUID();

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "owner_name")
    private String ownerName;

    @Column(name = "mobile", nullable = false)
    private String mobile;

    @Column(name = "email")
    private String email;

    @Column(name = "address")
    private String address;

    @Column(name = "city")
    private String city;

    @Column(name = "district")
    private String district;

    @Column(name = "state")
    private String state;

    @Column(name = "pincode")
    private String pincode;

    @Column(name = "business_info")
    private String businessInfo;

    @Convert(converter = StockReceiptMode.JpaConverter.class)
    @Column(name = "stock_receipt_mode", nullable = false)
    private StockReceiptMode stockReceiptMode = StockReceiptMode.ON_CONFIRM;

    /** Required; the firm-creation use case sets it (default: the business date of creation). */
    @Column(name = "go_live_date", nullable = false)
    private LocalDate goLiveDate;

    @Column(name = "fy_start_month", nullable = false)
    private Short fyStartMonth = (short) 4;

    @Convert(converter = Language.JpaConverter.class)
    @Column(name = "default_bill_language", nullable = false)
    private Language defaultBillLanguage = Language.EN;

    @Column(name = "lock_date")
    private LocalDate lockDate;

    @Column(name = "settings_changed_at", nullable = false)
    private Instant settingsChangedAt;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @PrePersist
    protected void onCreateFirm() {
        Instant now = Instant.now();
        if (settingsChangedAt == null) {
            settingsChangedAt = now;
        }
    }
}
