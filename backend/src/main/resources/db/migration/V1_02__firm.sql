-- =====================================================================
-- Module: FIRM
-- Tables: firms, firm_roles, firm_role_permissions, firm_memberships,
--         firm_membership_permissions, godowns, document_sequences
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
--   - Permissions (docs/permissions-plan.md): the list of permission keys is
--     fixed in the backend (Permission enum); a key it does not know is
--     never written. Only staff memberships have permission rows; owners
--     have everything and none are stored. "See" comes with the rest of its
--     area: a set that has, say, purchase.confirm without purchase.view is
--     refused.
--   - New firm setup also creates the four starter roles with their ticks
--     (Staff, Buying agent, Accountant, Godown keeper). A new staff member
--     gets the ticks of the chosen role (Staff by default) copied onto their
--     membership; firm_role_id records the role last applied.
--   - A role is a preset, copied not linked: changing a role's ticks never
--     changes members' ticks, except through "apply to users with this role".
--     Deleting a role first sets firm_role_id to null on its members (they
--     keep their ticks and show "No role").
--   - starter_key marks the four starter roles and never changes. While a
--     starter role still has its English starter name, the frontend shows
--     it translated (by starter_key); once renamed, it shows the name typed.
--     A new staff member gets the 'staff' starter role unless another is
--     chosen.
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

CREATE TABLE firm_roles (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id   uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,   -- the id used in URLs and the API
    firm_id     bigint      NOT NULL REFERENCES firms (id),
    name        text        NOT NULL CHECK (btrim(name) <> ''),
    -- Marks the four starter roles; never changes, also after a rename.
    starter_key text        CHECK (starter_key IN ('staff', 'buying_agent', 'accountant', 'godown_keeper')),
    created_by  bigint      REFERENCES users (id),
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_by  bigint      REFERENCES users (id),
    updated_at  timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT firm_roles_firm_id_uq UNIQUE (firm_id, id)
);
CREATE UNIQUE INDEX firm_roles_name_uq    ON firm_roles (firm_id, lower(name));
CREATE UNIQUE INDEX firm_roles_starter_uq ON firm_roles (firm_id, starter_key) WHERE starter_key IS NOT NULL;

CREATE TABLE firm_role_permissions (
    firm_role_id   bigint NOT NULL REFERENCES firm_roles (id) ON DELETE CASCADE,
    permission_key text   NOT NULL CHECK (permission_key ~ '^[a-z_]+\.[a-z_]+$'),   -- e.g. 'purchase.cancel'

    CONSTRAINT firm_role_permissions_pk PRIMARY KEY (firm_role_id, permission_key)
);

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
    firm_role_id   bigint,       -- the role whose ticks were last applied; null for owners and "No role"
    created_by bigint      REFERENCES users (id),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_by bigint      REFERENCES users (id),
    updated_at timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT firm_memberships_uq UNIQUE (firm_id, user_id),
    CONSTRAINT firm_memberships_firm_id_uq UNIQUE (firm_id, id),
    CONSTRAINT firm_memberships_role_fk    FOREIGN KEY (firm_id, firm_role_id) REFERENCES firm_roles (firm_id, id),
    CONSTRAINT firm_memberships_invite_ck
        CHECK (status <> 'invited' OR (invited_by IS NOT NULL AND invited_at IS NOT NULL)),
    CONSTRAINT firm_memberships_owner_role_ck CHECK (role <> 'owner' OR firm_role_id IS NULL)
);
CREATE INDEX firm_memberships_user_ix ON firm_memberships (user_id);
CREATE INDEX firm_memberships_role_ix ON firm_memberships (firm_role_id) WHERE firm_role_id IS NOT NULL;

-- A staff member's own ticks: the only thing the server checks (owners have everything).
CREATE TABLE firm_membership_permissions (
    firm_membership_id bigint NOT NULL REFERENCES firm_memberships (id) ON DELETE CASCADE,
    permission_key     text   NOT NULL CHECK (permission_key ~ '^[a-z_]+\.[a-z_]+$'),

    CONSTRAINT firm_membership_permissions_pk PRIMARY KEY (firm_membership_id, permission_key)
);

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
