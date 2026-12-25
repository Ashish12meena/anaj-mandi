-- =====================================================================
-- Module: PURCHASE
-- Tables: purchases, purchase_charge_lines, stock_receipts
-- Data Model v2 §7.1-7.3, §11.1, §12.1, §12.3  |  PRD v2 §9, §11.2
--
-- Drafts may be incomplete. Once status leaves 'draft', every
-- calculation result must be present (purchases_complete_ck).
--
-- Backend must enforce:
--   - Confirm (one transaction, Data Model §12.1): lock check -> number from
--     document_sequences -> recalculate + snapshot + charge lines -> journal
--     -> firm-pays expenses -> (on_confirm) receipt + stock movement + stock
--     balance -> auto-allocate farmer advances -> statuses -> audit.
--   - Confirmed/cancelled: no change to financial fields, no delete.
--     Editable (record-only, never change an amount): notes, vehicle_no,
--     lot_ref, weighment_ref, variety, quality_note (+ status caches,
--     cancel fields). Each edit writes an audit_log entry; blocked when locked.
--     Charge lines of a non-draft purchase never change.
--   - financial_year = financial year of purchase_date.
--   - farmer_id is a 'farmer'; crop is a system crop or the firm's own.
--   - Sum of active stock_receipts <= net_weight_kg; receipts only for
--     confirmed purchases.
--   - Cancel: owner only, reason, not locked, stock must not go negative
--     (Data Model §12.3).
--   - Part-filled bag (bags mode): gross = bag_count x bag_weight_kg +
--     extra_weight_kg. Per-bag charges use bag_count + 1 when the firm
--     mandi's part-bag rule counts it (rule and result kept in
--     calc_snapshot); per-bag weight deduction uses bag_count only.
--   - Waiting for payment (Dashboard, Farmer payments): confirmed purchases
--     with payment_status <> 'paid', oldest first (purchases_unpaid_ix).
-- =====================================================================

CREATE TABLE purchases (
    id                            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id                     uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,   -- the id used in URLs and the API
    firm_id                       bigint        NOT NULL REFERENCES firms (id),

    -- Identity
    purchase_no                   text,         -- on confirmation, e.g. P/2026-27/0001
    financial_year                text          CHECK (financial_year ~ '^[0-9]{4}-[0-9]{2}$'),
    purchase_date                 date          NOT NULL,

    -- Links
    firm_mandi_id                 bigint        NOT NULL,
    farmer_id                     bigint,
    crop_id                       bigint        REFERENCES crops (id),
    godown_id                     bigint,

    -- Crop details (record only)
    variety                       text,
    moisture_percent              numeric(7,4)  CHECK (moisture_percent BETWEEN 0 AND 100),
    quality_note                  text,

    -- Other optional
    lot_ref                       text,
    vehicle_no                    text,
    vehicle_count                 integer       NOT NULL DEFAULT 1 CHECK (vehicle_count >= 1),
    weighment_ref                 text,
    notes                         text,

    -- Bag and weight inputs
    weight_input_mode             text          NOT NULL DEFAULT 'bags' CHECK (weight_input_mode IN ('bags', 'actual')),
    bag_count                     integer       CHECK (bag_count >= 0),
    bag_weight_kg                 numeric(14,3) CHECK (bag_weight_kg > 0),
    bag_weight_source             text          CHECK (bag_weight_source IN ('transaction', 'mandi_crop', 'crop', 'manual')),
    extra_weight_kg               numeric(14,3) CHECK (extra_weight_kg > 0),   -- loose weight of a part-filled bag (bags mode)
    actual_weight_kg              numeric(14,3) CHECK (actual_weight_kg > 0),

    -- Weight results (unrounded + rounded)
    gross_weight_kg_unrounded     numeric(20,6),
    gross_weight_kg               numeric(14,3),
    weight_deduction_kg_unrounded numeric(20,6),
    weight_deduction_kg           numeric(14,3),
    net_weight_kg_unrounded       numeric(20,6),
    net_weight_kg                 numeric(14,3) CHECK (net_weight_kg > 0),
    amount_weight_kg              numeric(14,3),

    -- Rate
    rate                          numeric(14,4) CHECK (rate >= 0),
    rate_unit                     text          CHECK (rate_unit IN ('per_quintal', 'per_kg', 'per_bag')),

    -- Amounts
    gross_amount_unrounded        numeric(20,6),
    gross_amount                  numeric(14,2),
    farmer_deductions_total       numeric(14,2),
    firm_charges_total            numeric(14,2),
    net_payable_unrounded         numeric(20,6),
    net_payable                   numeric(14,2) CHECK (net_payable >= 0),

    -- Costing: gross amount / net weight
    cost_per_kg                   numeric(18,6),

    -- Inputs, every rule used (ids + values), every intermediate value
    calc_snapshot                 jsonb,

    -- Statuses (separate facts, PRD §21). stock_status / payment_status are
    -- caches updated in the same transaction as receipts / allocations.
    status                        text          NOT NULL DEFAULT 'draft'
                                  CHECK (status IN ('draft', 'confirmed', 'cancelled')),
    stock_status                  text          NOT NULL DEFAULT 'not_received'
                                  CHECK (stock_status IN ('not_received', 'partially_received', 'received')),
    payment_status                text          NOT NULL DEFAULT 'unpaid'
                                  CHECK (payment_status IN ('unpaid', 'partially_paid', 'paid')),

    -- Audit
    confirmed_by                  bigint        REFERENCES users (id),
    confirmed_at                  timestamptz,
    cancelled_by                  bigint        REFERENCES users (id),
    cancelled_at                  timestamptz,
    cancel_reason                 text,
    created_by                    bigint        REFERENCES users (id),
    created_at                    timestamptz   NOT NULL DEFAULT now(),
    updated_by                    bigint        REFERENCES users (id),
    updated_at                    timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT purchases_firm_id_uq UNIQUE (firm_id, id),
    CONSTRAINT purchases_no_uq      UNIQUE (firm_id, financial_year, purchase_no),
    CONSTRAINT purchases_mandi_fk   FOREIGN KEY (firm_id, firm_mandi_id) REFERENCES firm_mandis (firm_id, id),
    CONSTRAINT purchases_farmer_fk  FOREIGN KEY (firm_id, farmer_id)     REFERENCES parties (firm_id, id),
    CONSTRAINT purchases_godown_fk  FOREIGN KEY (firm_id, godown_id)     REFERENCES godowns (firm_id, id),

    CONSTRAINT purchases_complete_ck CHECK (status = 'draft' OR num_nulls(
        purchase_no, financial_year, farmer_id, crop_id,
        gross_weight_kg_unrounded, gross_weight_kg, weight_deduction_kg_unrounded, weight_deduction_kg,
        net_weight_kg_unrounded, net_weight_kg, amount_weight_kg,
        rate, rate_unit, gross_amount_unrounded, gross_amount, farmer_deductions_total,
        firm_charges_total, net_payable_unrounded, net_payable, cost_per_kg, calc_snapshot,
        confirmed_by, confirmed_at) = 0),
    CONSTRAINT purchases_weight_inputs_ck CHECK (status = 'draft' OR
        (weight_input_mode = 'bags'   AND bag_count IS NOT NULL AND bag_weight_kg IS NOT NULL AND bag_weight_source IS NOT NULL) OR
        (weight_input_mode = 'actual' AND actual_weight_kg IS NOT NULL)),
    CONSTRAINT purchases_extra_weight_ck CHECK (extra_weight_kg IS NULL OR weight_input_mode = 'bags'),
    CONSTRAINT purchases_cancel_ck CHECK (status <> 'cancelled' OR
        (cancelled_by IS NOT NULL AND cancelled_at IS NOT NULL AND btrim(coalesce(cancel_reason, '')) <> '')),
    CONSTRAINT purchases_draft_ck CHECK (status <> 'draft' OR
        (purchase_no IS NULL AND stock_status = 'not_received' AND payment_status = 'unpaid'))
);
CREATE INDEX purchases_date_ix   ON purchases (firm_id, purchase_date);
CREATE INDEX purchases_farmer_ix ON purchases (firm_id, farmer_id, purchase_date);
CREATE INDEX purchases_status_ix ON purchases (firm_id, status, stock_status, payment_status);
CREATE INDEX purchases_unpaid_ix ON purchases (firm_id, farmer_id, purchase_date)
    WHERE status = 'confirmed' AND payment_status <> 'paid';

CREATE TABLE purchase_charge_lines (
    id                          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    firm_id                     bigint        NOT NULL REFERENCES firms (id),
    purchase_id                 bigint        NOT NULL,
    charge_rule_id              bigint,       -- null = one-off line for this purchase
    sort_order                  integer       NOT NULL DEFAULT 0,
    -- Copied from the rule at calculation time
    name_en                     text          NOT NULL,
    name_hi                     text,
    basis                       text          NOT NULL
                                CHECK (basis IN ('per_quintal', 'per_kg', 'per_bag', 'per_vehicle', 'percent', 'fixed')),
    rate                        numeric(14,4) NOT NULL CHECK (rate >= 0),
    treatment                   text          NOT NULL CHECK (treatment IN ('deduct_from_farmer', 'firm_pays')),
    expense_category_id         bigint,
    -- Calculation
    base_value                  numeric(18,4) NOT NULL,   -- qtl, kg, bags, vehicles, or Rs for percent
    calculated_amount_unrounded numeric(20,6) NOT NULL,
    calculated_amount           numeric(14,2) NOT NULL,
    is_removed                  boolean       NOT NULL DEFAULT false,   -- auto line removed by user (kept for audit)
    is_overridden               boolean       NOT NULL DEFAULT false,
    override_amount             numeric(14,2),
    override_reason             text,
    final_amount                numeric(14,2) NOT NULL CHECK (final_amount >= 0),
    created_by                  bigint        REFERENCES users (id),
    created_at                  timestamptz   NOT NULL DEFAULT now(),
    updated_by                  bigint        REFERENCES users (id),
    updated_at                  timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT pcl_firm_id_uq  UNIQUE (firm_id, id),
    CONSTRAINT pcl_purchase_fk FOREIGN KEY (firm_id, purchase_id)         REFERENCES purchases (firm_id, id) ON DELETE CASCADE,
    CONSTRAINT pcl_rule_fk     FOREIGN KEY (firm_id, charge_rule_id)      REFERENCES charge_rules (firm_id, id),
    CONSTRAINT pcl_category_fk FOREIGN KEY (firm_id, expense_category_id) REFERENCES expense_categories (firm_id, id),
    CONSTRAINT pcl_category_ck CHECK (treatment <> 'firm_pays' OR expense_category_id IS NOT NULL),
    CONSTRAINT pcl_override_ck CHECK (NOT is_overridden OR
        (override_amount IS NOT NULL AND btrim(coalesce(override_reason, '')) <> '')),
    CONSTRAINT pcl_final_ck CHECK (
        (is_removed AND final_amount = 0) OR
        (NOT is_removed AND is_overridden     AND final_amount = override_amount) OR
        (NOT is_removed AND NOT is_overridden AND final_amount = calculated_amount))
);
CREATE INDEX pcl_purchase_ix ON purchase_charge_lines (purchase_id);

CREATE TABLE stock_receipts (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id     uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,   -- the id used in URLs and the API
    firm_id       bigint        NOT NULL REFERENCES firms (id),
    purchase_id   bigint        NOT NULL,
    godown_id     bigint        NOT NULL,
    receipt_date  date          NOT NULL,
    quantity_kg   numeric(14,3) NOT NULL CHECK (quantity_kg > 0),
    bag_count     integer       CHECK (bag_count >= 0),
    notes         text,
    status        text          NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'cancelled')),
    cancelled_by  bigint        REFERENCES users (id),
    cancelled_at  timestamptz,
    cancel_reason text,
    created_by    bigint        REFERENCES users (id),
    created_at    timestamptz   NOT NULL DEFAULT now(),
    updated_by    bigint        REFERENCES users (id),
    updated_at    timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT stock_receipts_firm_id_uq  UNIQUE (firm_id, id),
    CONSTRAINT stock_receipts_purchase_fk FOREIGN KEY (firm_id, purchase_id) REFERENCES purchases (firm_id, id),
    CONSTRAINT stock_receipts_godown_fk   FOREIGN KEY (firm_id, godown_id)   REFERENCES godowns (firm_id, id),
    CONSTRAINT stock_receipts_cancel_ck   CHECK (status <> 'cancelled' OR (cancelled_by IS NOT NULL AND cancelled_at IS NOT NULL))
);
CREATE INDEX stock_receipts_purchase_ix ON stock_receipts (purchase_id);
