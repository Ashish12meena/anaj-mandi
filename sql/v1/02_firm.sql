-- =====================================================================
-- Module: FIRM
-- Tables: firms, firm_memberships, godowns, document_sequences
-- Data Model v2 §3.3, §5.1, §5.7  |  PRD v2 §4.2-4.6, §18
-- (Cash/bank accounts and expense categories are in 05_ledger.sql
--  because each one has its own ledger account.)
--
-- Firm isolation pattern used in every firm-owned table from here on:
-- UNIQUE (firm_id, id), and links to other firm-owned rows are two-column
-- foreign keys (firm_id, x_id). The database then refuses, for example,
-- a purchase whose farmer belongs to a different firm.
--
-- Backend must enforce:
--   - The user who creates a firm gets an 'owner' membership (same transaction).
--   - A firm always has at least one active owner.
--   - lock_date can never be later than today (India time).
--   - New firm setup (same transaction): system ledger accounts, 10 expense
--     categories, one Cash account, "Main godown" (is_default), firm mandi
--     with standard settings copied. See README §4.
--   - last_active_at: set when the member opens or works in the firm, at
--     most once every 5 minutes (Settings -> Users shows it).
--   - Document numbers: lock the document_sequences row (SELECT ... FOR
--     UPDATE), use next_number, increment; assign only on confirmation.
-- =====================================================================

CREATE TABLE firms (
    id                    bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id             uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,   -- the id used in URLs and the API
    name                  text        NOT NULL CHECK (btrim(name) <> ''),
    owner_name            text,
    mobile                text        NOT NULL CHECK (mobile ~ '^\+91[6-9][0-9]{9}$'),   -- Indian mobile, e.g. +919876543210
    email                 text,
    address               text,
    city                  text,
    district              text,
    state                 text,
    pincode               text        CHECK (pincode ~ '^[1-9][0-9]{5}$'),
    business_info         text,       -- e.g. mandi licence number
    stock_receipt_mode    text        NOT NULL DEFAULT 'on_confirm'
                          CHECK (stock_receipt_mode IN ('on_confirm', 'on_receipt')),
    go_live_date          date        NOT NULL DEFAULT CURRENT_DATE,
    fy_start_month        smallint    NOT NULL DEFAULT 4 CHECK (fy_start_month = 4),   -- April-March only (PRD §18)
    default_bill_language text        NOT NULL DEFAULT 'en' CHECK (default_bill_language IN ('en', 'hi')),
    lock_date             date,       -- books locked up to this date (inclusive); null = nothing locked
    settings_changed_at   timestamptz NOT NULL DEFAULT now(),   -- bump on any calculation-setting change (offline calculator)
    is_active             boolean     NOT NULL DEFAULT true,    -- deactivated, never deleted
    created_by            bigint      NOT NULL REFERENCES users (id),
    created_at            timestamptz NOT NULL DEFAULT now(),
    updated_by            bigint      REFERENCES users (id),
    updated_at            timestamptz NOT NULL DEFAULT now()
);
-- Default godown / default mandi = the godowns / firm_mandis row with is_default = true.

CREATE TABLE firm_memberships (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id  uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,   -- the id used in URLs and the API
    firm_id    bigint      NOT NULL REFERENCES firms (id),
    user_id    bigint      NOT NULL REFERENCES users (id),
    role       text        NOT NULL CHECK (role IN ('owner', 'staff')),
    status     text        NOT NULL DEFAULT 'active' CHECK (status IN ('invited', 'active', 'deactivated')),
    invited_by bigint      REFERENCES users (id),
    invited_at timestamptz,
    last_active_at timestamptz,  -- last time this member used this firm; null = never
    created_by bigint      REFERENCES users (id),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_by bigint      REFERENCES users (id),
    updated_at timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT firm_memberships_uq UNIQUE (firm_id, user_id),
    CONSTRAINT firm_memberships_invite_ck
        CHECK (status <> 'invited' OR (invited_by IS NOT NULL AND invited_at IS NOT NULL))
);
CREATE INDEX firm_memberships_user_ix ON firm_memberships (user_id);

CREATE TABLE godowns (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id  uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,   -- the id used in URLs and the API
    firm_id    bigint      NOT NULL REFERENCES firms (id),
    name       text        NOT NULL CHECK (btrim(name) <> ''),
    address    text,
    is_default boolean     NOT NULL DEFAULT false,
    is_active  boolean     NOT NULL DEFAULT true,
    created_by bigint      REFERENCES users (id),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_by bigint      REFERENCES users (id),
    updated_at timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT godowns_firm_id_uq        UNIQUE (firm_id, id),
    CONSTRAINT godowns_default_active_ck CHECK (NOT is_default OR is_active)
);
CREATE UNIQUE INDEX godowns_name_uq        ON godowns (firm_id, lower(name));
CREATE UNIQUE INDEX godowns_one_default_uq ON godowns (firm_id) WHERE is_default;

CREATE TABLE document_sequences (
    id             bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    firm_id        bigint      NOT NULL REFERENCES firms (id),
    doc_type       text        NOT NULL CHECK (doc_type IN ('purchase', 'sale', 'payment', 'receipt', 'expense')),
    financial_year text        NOT NULL CHECK (financial_year ~ '^[0-9]{4}-[0-9]{2}$'),   -- '2026-27'
    prefix         text        NOT NULL,   -- default P, S, PAY, RCT, EXP
    next_number    integer     NOT NULL DEFAULT 1 CHECK (next_number >= 1),
    created_by     bigint      REFERENCES users (id),
    created_at     timestamptz NOT NULL DEFAULT now(),
    updated_by     bigint      REFERENCES users (id),
    updated_at     timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT document_sequences_uq UNIQUE (firm_id, doc_type, financial_year)
);
