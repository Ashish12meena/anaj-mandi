-- =====================================================================
-- Module: SETTINGS (firm + mandi calculation settings)
-- Tables: firm_mandis, charge_rules, weight_deduction_rules,
--         rounding_rules, mandi_crop_defaults, firm_crop_defaults
-- Data Model v2 §5.2-5.6, §5.8  |  PRD v2 §5.3-5.8
--
-- btree_gist lets an exclusion constraint combine "same mandi + same
-- target" with "date ranges overlap", so two rules for the same thing
-- can never be active on the same date. (Built-in PostgreSQL extension.)
--
-- Backend must enforce:
--   - Exactly one default firm mandi per firm (the index allows at most one).
--   - A rate change closes the old row (effective_to) and inserts a new
--     row; never edit an old rule.
--   - Crop on a rule = a system crop or the firm's own crop.
--   - On any insert/update here, set firms.settings_changed_at = now().
--   - Part-filled bag rule (firm_mandis.part_bag_mode / part_bag_min_kg):
--     copied from the mandi when the firm adds it; the firm may change it.
--     Not dated: each purchase keeps the rule it used in calc_snapshot.
--     The per-bag weight deduction always uses full bags only.
--   - Adding a mandi / applying a standard update: Data Model §5.8.
--     "Updated standard charges available" when
--     mandis.standard_settings_version > firm_mandis.applied_standard_version.
-- =====================================================================

CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE firm_mandis (
    id                       bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    firm_id                  bigint      NOT NULL REFERENCES firms (id),
    mandi_id                 bigint      NOT NULL REFERENCES mandis (id),
    is_default               boolean     NOT NULL DEFAULT false,
    amount_weight_basis      text        NOT NULL DEFAULT 'net_weight'
                             CHECK (amount_weight_basis IN ('net_weight', 'gross_weight')),
    part_bag_mode            text        NOT NULL DEFAULT 'never'
                             CHECK (part_bag_mode IN ('never', 'any_weight', 'from_kg')),
    part_bag_min_kg          numeric(14,3),
    applied_standard_version integer     NOT NULL DEFAULT 0,
    is_active                boolean     NOT NULL DEFAULT true,
    created_by               bigint      REFERENCES users (id),
    created_at               timestamptz NOT NULL DEFAULT now(),
    updated_by               bigint      REFERENCES users (id),
    updated_at               timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT firm_mandis_firm_id_uq        UNIQUE (firm_id, id),
    CONSTRAINT firm_mandis_uq                UNIQUE (firm_id, mandi_id),
    CONSTRAINT firm_mandis_default_active_ck CHECK (NOT is_default OR is_active),
    CONSTRAINT firm_mandis_part_bag_ck CHECK (
        (part_bag_mode = 'from_kg' AND part_bag_min_kg IS NOT NULL AND part_bag_min_kg > 0) OR
        (part_bag_mode <> 'from_kg' AND part_bag_min_kg IS NULL))
);
CREATE UNIQUE INDEX firm_mandis_one_default_uq ON firm_mandis (firm_id) WHERE is_default;

CREATE TABLE charge_rules (
    id                      bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id               uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,   -- the id used in URLs and the API
    firm_id                 bigint        NOT NULL REFERENCES firms (id),
    firm_mandi_id           bigint        NOT NULL,
    crop_id                 bigint        REFERENCES crops (id),   -- null = all crops
    applies_to              text          NOT NULL CHECK (applies_to IN ('purchase', 'sale')),
    name_en                 text          NOT NULL CHECK (btrim(name_en) <> ''),
    name_hi                 text,         -- used on Hindi bills
    description             text,
    basis                   text          NOT NULL
                            CHECK (basis IN ('per_quintal', 'per_kg', 'per_bag', 'per_vehicle', 'percent', 'fixed')),
    rate                    numeric(14,4) NOT NULL CHECK (rate >= 0),   -- rate, % or fixed Rs
    treatment               text          NOT NULL,
    expense_category_id     bigint,
    auto_apply              boolean       NOT NULL DEFAULT true,
    sort_order              integer       NOT NULL DEFAULT 0,
    effective_from          date          NOT NULL,
    effective_to            date,         -- null = open-ended
    is_active               boolean       NOT NULL DEFAULT true,
    source_standard_rule_id bigint        REFERENCES standard_charge_rules (id),
    created_by              bigint        REFERENCES users (id),
    created_at              timestamptz   NOT NULL DEFAULT now(),
    updated_by              bigint        REFERENCES users (id),
    updated_at              timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT charge_rules_firm_id_uq   UNIQUE (firm_id, id),
    CONSTRAINT charge_rules_mandi_fk     FOREIGN KEY (firm_id, firm_mandi_id)       REFERENCES firm_mandis (firm_id, id),
    CONSTRAINT charge_rules_category_fk  FOREIGN KEY (firm_id, expense_category_id) REFERENCES expense_categories (firm_id, id),
    CONSTRAINT charge_rules_treatment_ck CHECK (
        (applies_to = 'purchase' AND treatment IN ('deduct_from_farmer', 'firm_pays')) OR
        (applies_to = 'sale'     AND treatment IN ('deduct_from_invoice', 'firm_pays', 'other_party'))),
    CONSTRAINT charge_rules_category_ck  CHECK (treatment <> 'firm_pays' OR expense_category_id IS NOT NULL),
    CONSTRAINT charge_rules_percent_ck   CHECK (basis <> 'percent' OR rate <= 100),
    CONSTRAINT charge_rules_dates_ck     CHECK (effective_to IS NULL OR effective_to >= effective_from)
);
CREATE INDEX charge_rules_lookup_ix ON charge_rules (firm_id, firm_mandi_id, applies_to, effective_from);

CREATE TABLE weight_deduction_rules (
    id                      bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id               uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,   -- the id used in URLs and the API
    firm_id                 bigint        NOT NULL REFERENCES firms (id),
    firm_mandi_id           bigint        NOT NULL,
    crop_id                 bigint        REFERENCES crops (id),
    basis                   text          NOT NULL CHECK (basis IN ('per_bag_kg', 'per_quintal_kg', 'percent_of_gross')),
    value                   numeric(12,4) NOT NULL CHECK (value >= 0),
    effective_from          date          NOT NULL,
    effective_to            date,
    is_active               boolean       NOT NULL DEFAULT true,
    source_standard_rule_id bigint        REFERENCES standard_weight_deduction_rules (id),
    created_by              bigint        REFERENCES users (id),
    created_at              timestamptz   NOT NULL DEFAULT now(),
    updated_by              bigint        REFERENCES users (id),
    updated_at              timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT wdr_firm_id_uq UNIQUE (firm_id, id),
    CONSTRAINT wdr_mandi_fk   FOREIGN KEY (firm_id, firm_mandi_id) REFERENCES firm_mandis (firm_id, id),
    CONSTRAINT wdr_percent_ck CHECK (basis <> 'percent_of_gross' OR value <= 100),
    CONSTRAINT wdr_dates_ck   CHECK (effective_to IS NULL OR effective_to >= effective_from)
);
CREATE INDEX wdr_lookup_ix ON weight_deduction_rules (firm_id, firm_mandi_id, effective_from);

CREATE TABLE rounding_rules (
    id                      bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id               uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,   -- the id used in URLs and the API
    firm_id                 bigint        NOT NULL REFERENCES firms (id),
    firm_mandi_id           bigint        NOT NULL,
    target                  text          NOT NULL
                            CHECK (target IN ('bag_weight', 'gross_weight', 'weight_deduction', 'net_weight',
                                              'charge_amount', 'gross_amount', 'net_payable')),
    precision               numeric(12,4) NOT NULL CHECK (precision > 0),
    mode                    text          NOT NULL CHECK (mode IN ('half_up', 'half_down', 'up', 'down')),
    effective_from          date          NOT NULL,
    effective_to            date,
    is_active               boolean       NOT NULL DEFAULT true,
    source_standard_rule_id bigint        REFERENCES standard_rounding_rules (id),
    created_by              bigint        REFERENCES users (id),
    created_at              timestamptz   NOT NULL DEFAULT now(),
    updated_by              bigint        REFERENCES users (id),
    updated_at              timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT rounding_rules_firm_id_uq UNIQUE (firm_id, id),
    CONSTRAINT rounding_rules_mandi_fk   FOREIGN KEY (firm_id, firm_mandi_id) REFERENCES firm_mandis (firm_id, id),
    CONSTRAINT rounding_rules_dates_ck   CHECK (effective_to IS NULL OR effective_to >= effective_from),
    -- One active rule per target per firm mandi on any date.
    CONSTRAINT rounding_rules_no_overlap_ex EXCLUDE USING gist (
        firm_mandi_id WITH =,
        target        WITH =,
        daterange(effective_from, effective_to, '[]') WITH &&
    ) WHERE (is_active)
);

CREATE TABLE mandi_crop_defaults (
    id                      bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id               uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,   -- the id used in URLs and the API
    firm_id                 bigint        NOT NULL REFERENCES firms (id),
    firm_mandi_id           bigint        NOT NULL,
    crop_id                 bigint        NOT NULL REFERENCES crops (id),
    bag_weight_kg           numeric(14,3) NOT NULL CHECK (bag_weight_kg > 0),
    effective_from          date          NOT NULL,
    effective_to            date,
    is_active               boolean       NOT NULL DEFAULT true,
    source_standard_rule_id bigint        REFERENCES standard_crop_defaults (id),
    created_by              bigint        REFERENCES users (id),
    created_at              timestamptz   NOT NULL DEFAULT now(),
    updated_by              bigint        REFERENCES users (id),
    updated_at              timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT mandi_crop_defaults_firm_id_uq UNIQUE (firm_id, id),
    CONSTRAINT mandi_crop_defaults_mandi_fk   FOREIGN KEY (firm_id, firm_mandi_id) REFERENCES firm_mandis (firm_id, id),
    CONSTRAINT mandi_crop_defaults_dates_ck   CHECK (effective_to IS NULL OR effective_to >= effective_from),
    -- One active bag weight per crop per firm mandi on any date.
    CONSTRAINT mandi_crop_defaults_no_overlap_ex EXCLUDE USING gist (
        firm_mandi_id WITH =,
        crop_id       WITH =,
        daterange(effective_from, effective_to, '[]') WITH &&
    ) WHERE (is_active)
);

CREATE TABLE firm_crop_defaults (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    firm_id       bigint        NOT NULL REFERENCES firms (id),
    crop_id       bigint        NOT NULL REFERENCES crops (id),
    bag_weight_kg numeric(14,3) NOT NULL CHECK (bag_weight_kg > 0),
    created_by    bigint        REFERENCES users (id),
    created_at    timestamptz   NOT NULL DEFAULT now(),
    updated_by    bigint        REFERENCES users (id),
    updated_at    timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT firm_crop_defaults_uq UNIQUE (firm_id, crop_id)
);
