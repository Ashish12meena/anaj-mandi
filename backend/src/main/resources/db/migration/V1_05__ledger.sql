-- =====================================================================
-- Module: LEDGER
-- Tables: ledger_accounts, money_accounts, expense_categories,
--         journal_entries, journal_lines
-- Data Model v2 §5.7, §8  |  PRD v2 §13.2, §15.2, §17
-- money_accounts and expense_categories live here because each one has
-- its own ledger account.
--
-- Backend must enforce:
--   - Every journal entry has at least 2 lines and total debit = total credit.
--   - Journal entries and lines are append-only: never UPDATE or DELETE.
--     A cancellation posts a mirror entry (reverses_entry_id), dated on
--     the original date.
--   - party_id is required on Farmer payable lines (farmer) and Client
--     receivable lines (client), and empty on every other line.
--   - financial_year = financial year of entry_date (April-March).
--   - Posting rules: Data Model §8.3.
-- =====================================================================

-- Display names: a row with system_key is shown in the user's language
-- from the frontend translation file (key = system_key). Other rows
-- (cash/bank and category accounts) show the name as entered.
CREATE TABLE ledger_accounts (
    id           bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    firm_id      bigint      NOT NULL REFERENCES firms (id),
    code         text        NOT NULL,
    name_en      text        NOT NULL,   -- stored name / fallback
    account_type text        NOT NULL CHECK (account_type IN ('asset', 'liability', 'equity', 'income', 'expense')),
    system_key   text,       -- e.g. 'farmer_payable'; null for money-account and category accounts (README §4)
    is_system    boolean     NOT NULL DEFAULT true,
    is_active    boolean     NOT NULL DEFAULT true,
    created_by   bigint      REFERENCES users (id),
    created_at   timestamptz NOT NULL DEFAULT now(),
    updated_by   bigint      REFERENCES users (id),
    updated_at   timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT ledger_accounts_firm_id_uq UNIQUE (firm_id, id),
    CONSTRAINT ledger_accounts_code_uq    UNIQUE (firm_id, code)
);
CREATE UNIQUE INDEX ledger_accounts_system_key_uq ON ledger_accounts (firm_id, system_key) WHERE system_key IS NOT NULL;

CREATE TABLE money_accounts (
    id                bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id         uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,   -- the id used in URLs and the API
    firm_id           bigint      NOT NULL REFERENCES firms (id),
    name              text        NOT NULL CHECK (btrim(name) <> ''),
    type              text        NOT NULL CHECK (type IN ('cash', 'bank')),
    bank_name         text,
    account_no_last4  text        CHECK (account_no_last4 ~ '^[0-9]{4}$'),
    ifsc              text        CHECK (ifsc ~ '^[A-Z]{4}0[A-Z0-9]{6}$'),
    ledger_account_id bigint      NOT NULL,
    is_active         boolean     NOT NULL DEFAULT true,
    created_by        bigint      REFERENCES users (id),
    created_at        timestamptz NOT NULL DEFAULT now(),
    updated_by        bigint      REFERENCES users (id),
    updated_at        timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT money_accounts_firm_id_uq UNIQUE (firm_id, id),
    CONSTRAINT money_accounts_ledger_uq  UNIQUE (ledger_account_id),
    CONSTRAINT money_accounts_ledger_fk  FOREIGN KEY (firm_id, ledger_account_id) REFERENCES ledger_accounts (firm_id, id)
);
CREATE UNIQUE INDEX money_accounts_name_uq ON money_accounts (firm_id, lower(name));

CREATE TABLE expense_categories (
    id                bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id         uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,   -- the id used in URLs and the API
    firm_id           bigint      NOT NULL REFERENCES firms (id),
    name_en           text        NOT NULL CHECK (btrim(name_en) <> ''),
    -- Seeded categories (system_key set) are translated by the frontend from
    -- system_key. name_hi is only for categories the firm adds itself
    -- (optional; English name used when empty).
    name_hi           text,
    -- Fixed key of the 10 seeded categories (PRD §15.2); null for firm-added ones.
    system_key        text        CHECK (system_key IN ('labour', 'transport', 'loading', 'mandi_fee',
                                         'weighment', 'bags', 'rent', 'salary', 'electricity', 'misc')),
    ledger_account_id bigint      NOT NULL,
    is_active         boolean     NOT NULL DEFAULT true,
    created_by        bigint      REFERENCES users (id),
    created_at        timestamptz NOT NULL DEFAULT now(),
    updated_by        bigint      REFERENCES users (id),
    updated_at        timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT expense_categories_firm_id_uq UNIQUE (firm_id, id),
    CONSTRAINT expense_categories_ledger_uq  UNIQUE (ledger_account_id),
    CONSTRAINT expense_categories_ledger_fk  FOREIGN KEY (firm_id, ledger_account_id) REFERENCES ledger_accounts (firm_id, id)
);
CREATE UNIQUE INDEX expense_categories_name_uq ON expense_categories (firm_id, lower(name_en));
CREATE UNIQUE INDEX expense_categories_key_uq  ON expense_categories (firm_id, system_key) WHERE system_key IS NOT NULL;

CREATE TABLE journal_entries (
    id                bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    firm_id           bigint      NOT NULL REFERENCES firms (id),
    entry_date        date        NOT NULL,
    financial_year    text        NOT NULL CHECK (financial_year ~ '^[0-9]{4}-[0-9]{2}$'),
    source_type       text        NOT NULL
                      CHECK (source_type IN ('purchase', 'stock_receipt', 'sale', 'payment', 'expense',
                                             'farmer_adjustment_request', 'stock_adjustment',
                                             'opening_balance_entry')),
    source_id         bigint      NOT NULL,
    narration         text,
    reverses_entry_id bigint,
    created_by        bigint      REFERENCES users (id),
    created_at        timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT journal_entries_firm_id_uq  UNIQUE (firm_id, id),
    CONSTRAINT journal_entries_reverses_uq UNIQUE (reverses_entry_id),   -- reversed at most once
    CONSTRAINT journal_entries_reverses_fk FOREIGN KEY (firm_id, reverses_entry_id) REFERENCES journal_entries (firm_id, id)
);
CREATE INDEX journal_entries_source_ix ON journal_entries (firm_id, source_type, source_id);
CREATE INDEX journal_entries_date_ix   ON journal_entries (firm_id, entry_date);

CREATE TABLE journal_lines (
    id                bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    firm_id           bigint        NOT NULL REFERENCES firms (id),
    journal_entry_id  bigint        NOT NULL,
    ledger_account_id bigint        NOT NULL,
    party_id          bigint,
    debit             numeric(14,2) NOT NULL DEFAULT 0,
    credit            numeric(14,2) NOT NULL DEFAULT 0,
    created_at        timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT journal_lines_entry_fk   FOREIGN KEY (firm_id, journal_entry_id)  REFERENCES journal_entries (firm_id, id),
    CONSTRAINT journal_lines_account_fk FOREIGN KEY (firm_id, ledger_account_id) REFERENCES ledger_accounts (firm_id, id),
    CONSTRAINT journal_lines_party_fk   FOREIGN KEY (firm_id, party_id)          REFERENCES parties (firm_id, id),
    CONSTRAINT journal_lines_one_side_ck CHECK ((debit > 0 AND credit = 0) OR (credit > 0 AND debit = 0))
);
CREATE INDEX journal_lines_entry_ix   ON journal_lines (journal_entry_id);
CREATE INDEX journal_lines_account_ix ON journal_lines (firm_id, ledger_account_id);
CREATE INDEX journal_lines_party_ix   ON journal_lines (firm_id, party_id) WHERE party_id IS NOT NULL;
