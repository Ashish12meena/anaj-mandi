-- =====================================================================
-- Module: SALES
-- Tables: sales, sale_charge_lines
-- Data Model v2 §7.4-7.5, §11.2, §12.2  |  PRD v2 §14
--
-- Backend must enforce:
--   - Confirm (one transaction, Data Model §12.2): lock check -> lock the
--     stock_balances row -> block if quantity > available -> sale_no ->
--     calculate -> sale + cost journal entries -> stock movement -> firm-pays
--     expenses -> auto-allocate client advances -> statuses -> audit.
--   - Confirmed/cancelled: no change to financial fields, no delete.
--     Editable: notes, vehicle_no, client_ref (+ payment_status, cancel fields).
--   - financial_year = financial year of sale_date.
--   - client_id is a 'client'.
--   - 'other_party' charge lines have no money effect.
--   - Waiting for receipt (Dashboard, Client receipts): confirmed sales
--     with payment_status <> 'paid', oldest first (sales_unpaid_ix).
-- =====================================================================

CREATE TABLE sales (
    id                       bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id                uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,   -- the id used in URLs and the API
    firm_id                  bigint        NOT NULL REFERENCES firms (id),

    sale_no                  text,         -- e.g. S/2026-27/0001
    financial_year           text          CHECK (financial_year ~ '^[0-9]{4}-[0-9]{2}$'),
    sale_date                date          NOT NULL,

    client_id                bigint,
    crop_id                  bigint        REFERENCES crops (id),
    godown_id                bigint,
    firm_mandi_id            bigint,       -- optional

    bag_count                integer       CHECK (bag_count >= 0),
    vehicle_no               text,
    client_ref               text,
    notes                    text,

    quantity_kg              numeric(14,3) CHECK (quantity_kg > 0),
    rate                     numeric(14,4) CHECK (rate >= 0),
    rate_unit                text          CHECK (rate_unit IN ('per_quintal', 'per_kg', 'per_bag')),

    gross_amount             numeric(14,2),
    invoice_deductions_total numeric(14,2),
    firm_charges_total       numeric(14,2),
    net_receivable           numeric(14,2) CHECK (net_receivable >= 0),

    cost_per_kg              numeric(18,6),   -- godown + crop average at confirmation
    cost_of_goods            numeric(14,2),
    margin                   numeric(14,2),   -- may be negative

    calc_snapshot            jsonb,

    status                   text          NOT NULL DEFAULT 'draft'
                             CHECK (status IN ('draft', 'confirmed', 'cancelled')),
    payment_status           text          NOT NULL DEFAULT 'unpaid'
                             CHECK (payment_status IN ('unpaid', 'partially_paid', 'paid')),

    confirmed_by             bigint        REFERENCES users (id),
    confirmed_at             timestamptz,
    cancelled_by             bigint        REFERENCES users (id),
    cancelled_at             timestamptz,
    cancel_reason            text,
    created_by               bigint        REFERENCES users (id),
    created_at               timestamptz   NOT NULL DEFAULT now(),
    updated_by               bigint        REFERENCES users (id),
    updated_at               timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT sales_firm_id_uq UNIQUE (firm_id, id),
    CONSTRAINT sales_no_uq      UNIQUE (firm_id, financial_year, sale_no),
    CONSTRAINT sales_client_fk  FOREIGN KEY (firm_id, client_id)     REFERENCES parties (firm_id, id),
    CONSTRAINT sales_godown_fk  FOREIGN KEY (firm_id, godown_id)     REFERENCES godowns (firm_id, id),
    CONSTRAINT sales_mandi_fk   FOREIGN KEY (firm_id, firm_mandi_id) REFERENCES firm_mandis (firm_id, id),

    CONSTRAINT sales_complete_ck CHECK (status = 'draft' OR num_nulls(
        sale_no, financial_year, client_id, crop_id, godown_id, quantity_kg, rate, rate_unit,
        gross_amount, invoice_deductions_total, firm_charges_total, net_receivable,
        cost_per_kg, cost_of_goods, margin, calc_snapshot, confirmed_by, confirmed_at) = 0),
    CONSTRAINT sales_cancel_ck CHECK (status <> 'cancelled' OR
        (cancelled_by IS NOT NULL AND cancelled_at IS NOT NULL AND btrim(coalesce(cancel_reason, '')) <> '')),
    CONSTRAINT sales_draft_ck CHECK (status <> 'draft' OR (sale_no IS NULL AND payment_status = 'unpaid'))
);
CREATE INDEX sales_date_ix   ON sales (firm_id, sale_date);
CREATE INDEX sales_client_ix ON sales (firm_id, client_id, sale_date);
CREATE INDEX sales_unpaid_ix ON sales (firm_id, client_id, sale_date)
    WHERE status = 'confirmed' AND payment_status <> 'paid';

CREATE TABLE sale_charge_lines (
    id                          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    firm_id                     bigint        NOT NULL REFERENCES firms (id),
    sale_id                     bigint        NOT NULL,
    charge_rule_id              bigint,
    sort_order                  integer       NOT NULL DEFAULT 0,
    name_en                     text          NOT NULL,
    name_hi                     text,
    basis                       text          NOT NULL
                                CHECK (basis IN ('per_quintal', 'per_kg', 'per_bag', 'per_vehicle', 'percent', 'fixed')),
    rate                        numeric(14,4) NOT NULL CHECK (rate >= 0),
    treatment                   text          NOT NULL CHECK (treatment IN ('deduct_from_invoice', 'firm_pays', 'other_party')),
    expense_category_id         bigint,
    base_value                  numeric(18,4) NOT NULL,
    calculated_amount_unrounded numeric(20,6) NOT NULL,
    calculated_amount           numeric(14,2) NOT NULL,
    is_removed                  boolean       NOT NULL DEFAULT false,
    is_overridden               boolean       NOT NULL DEFAULT false,
    override_amount             numeric(14,2),
    override_reason             text,
    final_amount                numeric(14,2) NOT NULL CHECK (final_amount >= 0),
    created_by                  bigint        REFERENCES users (id),
    created_at                  timestamptz   NOT NULL DEFAULT now(),
    updated_by                  bigint        REFERENCES users (id),
    updated_at                  timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT scl_firm_id_uq  UNIQUE (firm_id, id),
    CONSTRAINT scl_sale_fk     FOREIGN KEY (firm_id, sale_id)             REFERENCES sales (firm_id, id) ON DELETE CASCADE,
    CONSTRAINT scl_rule_fk     FOREIGN KEY (firm_id, charge_rule_id)      REFERENCES charge_rules (firm_id, id),
    CONSTRAINT scl_category_fk FOREIGN KEY (firm_id, expense_category_id) REFERENCES expense_categories (firm_id, id),
    CONSTRAINT scl_category_ck CHECK (treatment <> 'firm_pays' OR expense_category_id IS NOT NULL),
    CONSTRAINT scl_override_ck CHECK (NOT is_overridden OR
        (override_amount IS NOT NULL AND btrim(coalesce(override_reason, '')) <> '')),
    CONSTRAINT scl_final_ck CHECK (
        (is_removed AND final_amount = 0) OR
        (NOT is_removed AND is_overridden     AND final_amount = override_amount) OR
        (NOT is_removed AND NOT is_overridden AND final_amount = calculated_amount))
);
CREATE INDEX scl_sale_ix ON sale_charge_lines (sale_id);
