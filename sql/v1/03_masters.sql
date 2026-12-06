-- =====================================================================
-- Module: MASTERS (platform administrator only)
-- Tables: mandis, crops, standard_charge_rules,
--         standard_weight_deduction_rules, standard_rounding_rules,
--         standard_crop_defaults
-- Data Model v2 §4  |  PRD v2 §5.1-5.2, §6
--
-- Standard settings are templates copied into a firm when it adds the
-- mandi, so they have no effective dates (the firm's copy is dated).
--
-- Publishing (admin "Publish to firms"): edits are not seen by firms that
-- already use the mandi until the administrator publishes them.
--   standard_settings_version      = the last PUBLISHED version (0 = never)
--   standard_settings_published_at = when it was published
--   standard_settings_edited_at    = last edit to any standard setting
--   changed_in_version             = the version a row's last edit belongs
--                                    to (published version + 1 until
--                                    published), so "what changed since
--                                    version N" is one query.
-- "Unpublished changes" = edited_at is set and (published_at is null or
-- edited_at > published_at).
--
-- Backend must enforce:
--   - Only platform administrators write these tables (firm users read).
--   - Exactly one active app default mandi.
--   - Any change to a mandi's standard settings (rows below, or the mandi's
--     amount_weight_basis / part_bag_mode / part_bag_min_kg): set the row's
--     changed_in_version to standard_settings_version + 1 and set
--     mandis.standard_settings_edited_at = now(). Firms see nothing yet.
--   - Publish (mandi active, has unpublished changes): in one transaction
--     increment standard_settings_version, set standard_settings_published_at,
--     write audit_log action 'publish_standard'. Firms with
--     firm_mandis.applied_standard_version < the new version then see
--     "Updated standard charges available".
--   - A new firm copies the CURRENT standard rows (unpublished edits
--     included: the firm is new, so there is nothing to surprise) and gets
--     firm_mandis.applied_standard_version = the published version, so a
--     later publish still shows the notice.
--   - Every administrator change writes audit_log with firm_id null.
--   - Standard rules may use system crops only (crops.firm_id is null).
--   - Firm-added crops (firm_id set) are visible only to that firm.
-- =====================================================================

CREATE TABLE mandis (
    id                        bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id                 uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,   -- the id used in URLs and the API
    name_en                   text        NOT NULL CHECK (btrim(name_en) <> ''),
    name_hi                   text,
    state                     text,
    district                  text,
    city                      text,
    address                   text,
    contact                   text,
    amount_weight_basis       text        NOT NULL DEFAULT 'net_weight'      -- standard, copied to firm_mandis
                              CHECK (amount_weight_basis IN ('net_weight', 'gross_weight')),
    -- Part-filled bag rule (standard, copied to firm_mandis): does the loose
    -- weight of a part-filled bag count as one more bag for per-bag charges?
    -- never / any_weight / from_kg (only when loose weight >= part_bag_min_kg).
    part_bag_mode             text        NOT NULL DEFAULT 'never'
                              CHECK (part_bag_mode IN ('never', 'any_weight', 'from_kg')),
    part_bag_min_kg           numeric(14,3),
    is_app_default            boolean     NOT NULL DEFAULT false,
    standard_settings_version integer     NOT NULL DEFAULT 0 CHECK (standard_settings_version >= 0),   -- last published
    standard_settings_published_at timestamptz,   -- null = never published
    standard_settings_edited_at    timestamptz,   -- last edit to any standard setting
    is_active                 boolean     NOT NULL DEFAULT true,   -- inactive = not selectable by new firms
    created_by                bigint      REFERENCES users (id),
    created_at                timestamptz NOT NULL DEFAULT now(),
    updated_by                bigint      REFERENCES users (id),
    updated_at                timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT mandis_default_active_ck CHECK (NOT is_app_default OR is_active),
    CONSTRAINT mandis_part_bag_ck CHECK (
        (part_bag_mode = 'from_kg' AND part_bag_min_kg IS NOT NULL AND part_bag_min_kg > 0) OR
        (part_bag_mode <> 'from_kg' AND part_bag_min_kg IS NULL)),
    CONSTRAINT mandis_published_ck CHECK ((standard_settings_version = 0) = (standard_settings_published_at IS NULL))
);
CREATE UNIQUE INDEX mandis_one_app_default_uq ON mandis (is_app_default) WHERE is_app_default;
CREATE UNIQUE INDEX mandis_name_uq
    ON mandis (lower(name_en), coalesce(lower(district), ''), coalesce(lower(state), ''));

CREATE TABLE crops (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id  uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,   -- the id used in URLs and the API
    firm_id    bigint      REFERENCES firms (id),   -- null = system crop
    name_en    text        NOT NULL CHECK (btrim(name_en) <> ''),
    name_hi    text,
    is_active  boolean     NOT NULL DEFAULT true,
    created_by bigint      REFERENCES users (id),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_by bigint      REFERENCES users (id),
    updated_at timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT crops_system_hindi_ck CHECK (firm_id IS NOT NULL OR name_hi IS NOT NULL)
);
CREATE UNIQUE INDEX crops_system_name_uq ON crops (lower(name_en)) WHERE firm_id IS NULL;
CREATE UNIQUE INDEX crops_firm_name_uq   ON crops (firm_id, lower(name_en)) WHERE firm_id IS NOT NULL;

CREATE TABLE standard_charge_rules (
    id                   bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id            uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,   -- the id used in URLs and the API
    mandi_id             bigint        NOT NULL REFERENCES mandis (id),
    crop_id              bigint        REFERENCES crops (id),   -- null = all crops
    applies_to           text          NOT NULL CHECK (applies_to IN ('purchase', 'sale')),
    name_en              text          NOT NULL CHECK (btrim(name_en) <> ''),
    name_hi              text,
    description          text,
    basis                text          NOT NULL
                         CHECK (basis IN ('per_quintal', 'per_kg', 'per_bag', 'per_vehicle', 'percent', 'fixed')),
    rate                 numeric(14,4) NOT NULL CHECK (rate >= 0),
    treatment            text          NOT NULL,
    -- Firm categories don't exist at admin level: name the category by its
    -- fixed key; copied to the firm's category with the same system_key.
    expense_category_key text          CHECK (expense_category_key IN ('labour', 'transport', 'loading', 'mandi_fee',
                                              'weighment', 'bags', 'rent', 'salary', 'electricity', 'misc')),
    auto_apply           boolean       NOT NULL DEFAULT true,
    sort_order           integer       NOT NULL DEFAULT 0,
    is_active            boolean       NOT NULL DEFAULT true,
    changed_in_version   integer       NOT NULL DEFAULT 0,
    created_by           bigint        REFERENCES users (id),
    created_at           timestamptz   NOT NULL DEFAULT now(),
    updated_by           bigint        REFERENCES users (id),
    updated_at           timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT std_charge_treatment_ck CHECK (
        (applies_to = 'purchase' AND treatment IN ('deduct_from_farmer', 'firm_pays')) OR
        (applies_to = 'sale'     AND treatment IN ('deduct_from_invoice', 'firm_pays', 'other_party'))),
    CONSTRAINT std_charge_category_ck CHECK (treatment <> 'firm_pays' OR expense_category_key IS NOT NULL),
    CONSTRAINT std_charge_percent_ck  CHECK (basis <> 'percent' OR rate <= 100)
);
CREATE INDEX std_charge_rules_mandi_ix ON standard_charge_rules (mandi_id);

CREATE TABLE standard_weight_deduction_rules (
    id                 bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id          uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,   -- the id used in URLs and the API
    mandi_id           bigint        NOT NULL REFERENCES mandis (id),
    crop_id            bigint        REFERENCES crops (id),
    basis              text          NOT NULL CHECK (basis IN ('per_bag_kg', 'per_quintal_kg', 'percent_of_gross')),
    value              numeric(12,4) NOT NULL CHECK (value >= 0),
    is_active          boolean       NOT NULL DEFAULT true,
    changed_in_version integer       NOT NULL DEFAULT 0,
    created_by         bigint        REFERENCES users (id),
    created_at         timestamptz   NOT NULL DEFAULT now(),
    updated_by         bigint        REFERENCES users (id),
    updated_at         timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT std_wdr_percent_ck CHECK (basis <> 'percent_of_gross' OR value <= 100)
);
CREATE INDEX std_wdr_mandi_ix ON standard_weight_deduction_rules (mandi_id);

CREATE TABLE standard_rounding_rules (
    id                 bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id          uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,   -- the id used in URLs and the API
    mandi_id           bigint        NOT NULL REFERENCES mandis (id),
    target             text          NOT NULL
                       CHECK (target IN ('bag_weight', 'gross_weight', 'weight_deduction', 'net_weight',
                                         'charge_amount', 'gross_amount', 'net_payable')),
    precision          numeric(12,4) NOT NULL CHECK (precision > 0),   -- 1, 0.5, 0.01 ...
    mode               text          NOT NULL CHECK (mode IN ('half_up', 'half_down', 'up', 'down')),
    is_active          boolean       NOT NULL DEFAULT true,
    changed_in_version integer       NOT NULL DEFAULT 0,
    created_by         bigint        REFERENCES users (id),
    created_at         timestamptz   NOT NULL DEFAULT now(),
    updated_by         bigint        REFERENCES users (id),
    updated_at         timestamptz   NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX std_rounding_target_uq ON standard_rounding_rules (mandi_id, target) WHERE is_active;

CREATE TABLE standard_crop_defaults (
    id                 bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id          uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,   -- the id used in URLs and the API
    mandi_id           bigint        NOT NULL REFERENCES mandis (id),
    crop_id            bigint        NOT NULL REFERENCES crops (id),
    bag_weight_kg      numeric(14,3) NOT NULL CHECK (bag_weight_kg > 0),
    is_active          boolean       NOT NULL DEFAULT true,
    changed_in_version integer       NOT NULL DEFAULT 0,
    created_by         bigint        REFERENCES users (id),
    created_at         timestamptz   NOT NULL DEFAULT now(),
    updated_by         bigint        REFERENCES users (id),
    updated_at         timestamptz   NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX std_crop_defaults_uq ON standard_crop_defaults (mandi_id, crop_id) WHERE is_active;
