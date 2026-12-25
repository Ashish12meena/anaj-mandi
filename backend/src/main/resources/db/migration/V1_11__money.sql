-- =====================================================================
-- Module: MONEY
-- Tables: payments, payment_allocations, expenses, farmer_adjustment_requests
-- Data Model v2 §7.7-7.10  |  PRD v2 §12, §13, §14.6, §15
--
-- Backend must enforce:
--   - payments.party_id is a 'farmer' for farmer_payment, a 'client' for
--     client_receipt.
--   - financial_year = financial year of the business date.
--   - Allocations: sum of active allocations <= payment amount, and
--     <= target outstanding; farmer payments only to that farmer's
--     purchases / opening balance, client receipts only to that client's
--     sales / opening balance, expense payments only to opening unpaid
--     expenses; allocation_date = payment_date; target confirmed/active.
--     Save auto-allocates oldest dues first (opening balance first).
--     Lock the target row, then the payment row (FOR UPDATE), in that order.
--   - Unallocated amount = advance.
--   - Cancelling a payment or its target releases its allocations.
--   - Expenses created from a 'firm_pays' charge line are cancelled only
--     together with their purchase / sale.
--   - Additional deduction: request by owner/staff, approve/reject by owner;
--     effective_date not locked; approval posts the journal entry.
-- =====================================================================

-- Every movement of firm money. Money in uses the receipt series (RCT/...),
-- money out uses the payment series (PAY/...).
CREATE TABLE payments (
    id                  bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id           uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,   -- the id used in URLs and the API
    firm_id             bigint        NOT NULL REFERENCES firms (id),
    voucher_no          text          NOT NULL,
    financial_year      text          NOT NULL CHECK (financial_year ~ '^[0-9]{4}-[0-9]{2}$'),
    payment_date        date          NOT NULL,
    kind                text          NOT NULL
                        CHECK (kind IN ('farmer_payment', 'client_receipt', 'expense_payment',
                                        'owner_capital_in', 'owner_withdrawal', 'account_transfer')),
    doc_series          text          GENERATED ALWAYS AS (
                            CASE WHEN kind IN ('client_receipt', 'owner_capital_in') THEN 'receipt' ELSE 'payment' END
                        ) STORED,
    money_account_id    bigint        NOT NULL,   -- for a transfer: the "from" account
    to_money_account_id bigint,                   -- account_transfer only
    party_id            bigint,                   -- farmer or client
    amount              numeric(14,2) NOT NULL CHECK (amount > 0),
    mode                text          NOT NULL CHECK (mode IN ('cash', 'upi', 'neft_rtgs', 'cheque', 'other')),
    reference           text,         -- UTR / cheque no.
    notes               text,
    status              text          NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'cancelled')),
    cancelled_by        bigint        REFERENCES users (id),
    cancelled_at        timestamptz,
    cancel_reason       text,
    created_by          bigint        REFERENCES users (id),
    created_at          timestamptz   NOT NULL DEFAULT now(),
    updated_by          bigint        REFERENCES users (id),
    updated_at          timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT payments_firm_id_uq    UNIQUE (firm_id, id),
    CONSTRAINT payments_voucher_uq    UNIQUE (firm_id, doc_series, financial_year, voucher_no),
    CONSTRAINT payments_account_fk    FOREIGN KEY (firm_id, money_account_id)    REFERENCES money_accounts (firm_id, id),
    CONSTRAINT payments_to_account_fk FOREIGN KEY (firm_id, to_money_account_id) REFERENCES money_accounts (firm_id, id),
    CONSTRAINT payments_party_fk      FOREIGN KEY (firm_id, party_id)            REFERENCES parties (firm_id, id),
    CONSTRAINT payments_kind_ck CHECK (
        (kind IN ('farmer_payment', 'client_receipt') AND party_id IS NOT NULL AND to_money_account_id IS NULL) OR
        (kind = 'account_transfer' AND party_id IS NULL AND to_money_account_id IS NOT NULL
                                   AND to_money_account_id <> money_account_id) OR
        (kind IN ('expense_payment', 'owner_capital_in', 'owner_withdrawal')
                                   AND party_id IS NULL AND to_money_account_id IS NULL)),
    CONSTRAINT payments_cancel_ck CHECK (status <> 'cancelled' OR
        (cancelled_by IS NOT NULL AND cancelled_at IS NOT NULL AND btrim(coalesce(cancel_reason, '')) <> ''))
);
CREATE INDEX payments_date_ix    ON payments (firm_id, payment_date);
CREATE INDEX payments_party_ix   ON payments (firm_id, party_id, payment_date) WHERE party_id IS NOT NULL;
CREATE INDEX payments_account_ix ON payments (firm_id, money_account_id, payment_date);

-- Exactly one target per row: three real foreign keys instead of
-- target_type + target_id, so the target must exist in the same firm.
CREATE TABLE payment_allocations (
    id                       bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    firm_id                  bigint        NOT NULL REFERENCES firms (id),
    payment_id               bigint        NOT NULL,
    purchase_id              bigint,
    sale_id                  bigint,
    opening_balance_entry_id bigint,
    amount                   numeric(14,2) NOT NULL CHECK (amount > 0),
    allocation_date          date          NOT NULL,   -- = payment date (used by the lock rule)
    status                   text          NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'released')),
    released_by              bigint        REFERENCES users (id),
    released_at              timestamptz,
    created_by               bigint        REFERENCES users (id),
    created_at               timestamptz   NOT NULL DEFAULT now(),
    updated_by               bigint        REFERENCES users (id),
    updated_at               timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT pa_payment_fk  FOREIGN KEY (firm_id, payment_id)               REFERENCES payments (firm_id, id),
    CONSTRAINT pa_purchase_fk FOREIGN KEY (firm_id, purchase_id)              REFERENCES purchases (firm_id, id),
    CONSTRAINT pa_sale_fk     FOREIGN KEY (firm_id, sale_id)                  REFERENCES sales (firm_id, id),
    CONSTRAINT pa_opening_fk  FOREIGN KEY (firm_id, opening_balance_entry_id) REFERENCES opening_balance_entries (firm_id, id),
    CONSTRAINT pa_one_target_ck CHECK (num_nonnulls(purchase_id, sale_id, opening_balance_entry_id) = 1),
    CONSTRAINT pa_released_ck   CHECK (status <> 'released' OR (released_by IS NOT NULL AND released_at IS NOT NULL))
);
CREATE INDEX pa_payment_ix  ON payment_allocations (payment_id) WHERE status = 'active';
CREATE INDEX pa_purchase_ix ON payment_allocations (purchase_id) WHERE purchase_id IS NOT NULL;
CREATE INDEX pa_sale_ix     ON payment_allocations (sale_id) WHERE sale_id IS NOT NULL;
CREATE INDEX pa_opening_ix  ON payment_allocations (opening_balance_entry_id) WHERE opening_balance_entry_id IS NOT NULL;

CREATE TABLE expenses (
    id                      bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id               uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,   -- the id used in URLs and the API
    firm_id                 bigint        NOT NULL REFERENCES firms (id),
    voucher_no              text          NOT NULL,   -- EXP/2026-27/0001
    financial_year          text          NOT NULL CHECK (financial_year ~ '^[0-9]{4}-[0-9]{2}$'),
    expense_date            date          NOT NULL,
    expense_category_id     bigint        NOT NULL,
    amount                  numeric(14,2) NOT NULL CHECK (amount > 0),
    payee_name              text,         -- free text (no vendor parties)
    payment_status          text          NOT NULL DEFAULT 'unpaid' CHECK (payment_status IN ('unpaid', 'paid')),
    payment_id              bigint,       -- the expense_payment that paid it
    -- Optional links
    purchase_id             bigint,
    sale_id                 bigint,
    godown_id               bigint,
    party_id                bigint,
    -- Set when created from a "paid by firm" charge line
    purchase_charge_line_id bigint,
    sale_charge_line_id     bigint,
    description             text,
    status                  text          NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'cancelled')),
    cancelled_by            bigint        REFERENCES users (id),
    cancelled_at            timestamptz,
    cancel_reason           text,
    created_by              bigint        REFERENCES users (id),
    created_at              timestamptz   NOT NULL DEFAULT now(),
    updated_by              bigint        REFERENCES users (id),
    updated_at              timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT expenses_firm_id_uq  UNIQUE (firm_id, id),
    CONSTRAINT expenses_voucher_uq  UNIQUE (firm_id, financial_year, voucher_no),
    CONSTRAINT expenses_pcl_uq      UNIQUE (purchase_charge_line_id),
    CONSTRAINT expenses_scl_uq      UNIQUE (sale_charge_line_id),
    CONSTRAINT expenses_category_fk FOREIGN KEY (firm_id, expense_category_id)     REFERENCES expense_categories (firm_id, id),
    CONSTRAINT expenses_payment_fk  FOREIGN KEY (firm_id, payment_id)              REFERENCES payments (firm_id, id),
    CONSTRAINT expenses_purchase_fk FOREIGN KEY (firm_id, purchase_id)             REFERENCES purchases (firm_id, id),
    CONSTRAINT expenses_sale_fk     FOREIGN KEY (firm_id, sale_id)                 REFERENCES sales (firm_id, id),
    CONSTRAINT expenses_godown_fk   FOREIGN KEY (firm_id, godown_id)               REFERENCES godowns (firm_id, id),
    CONSTRAINT expenses_party_fk    FOREIGN KEY (firm_id, party_id)                REFERENCES parties (firm_id, id),
    CONSTRAINT expenses_pcl_fk      FOREIGN KEY (firm_id, purchase_charge_line_id) REFERENCES purchase_charge_lines (firm_id, id),
    CONSTRAINT expenses_scl_fk      FOREIGN KEY (firm_id, sale_charge_line_id)     REFERENCES sale_charge_lines (firm_id, id),
    CONSTRAINT expenses_paid_ck       CHECK ((payment_status = 'paid') = (payment_id IS NOT NULL)),
    CONSTRAINT expenses_one_source_ck CHECK (num_nonnulls(purchase_charge_line_id, sale_charge_line_id) <= 1),
    CONSTRAINT expenses_cancel_ck     CHECK (status <> 'cancelled' OR
        (cancelled_by IS NOT NULL AND cancelled_at IS NOT NULL AND btrim(coalesce(cancel_reason, '')) <> ''))
);
CREATE INDEX expenses_date_ix   ON expenses (firm_id, expense_date);
CREATE INDEX expenses_unpaid_ix ON expenses (firm_id) WHERE payment_status = 'unpaid' AND status = 'active';

CREATE TABLE farmer_adjustment_requests (
    id               bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id        uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,   -- the id used in URLs and the API
    firm_id          bigint        NOT NULL REFERENCES firms (id),
    farmer_id        bigint        NOT NULL,
    purchase_id      bigint,
    request_date     date          NOT NULL,
    amount           numeric(14,2) NOT NULL CHECK (amount > 0),
    reason           text          NOT NULL CHECK (btrim(reason) <> ''),
    status           text          NOT NULL DEFAULT 'pending'
                     CHECK (status IN ('pending', 'approved', 'rejected', 'cancelled')),
    requested_by     bigint        NOT NULL REFERENCES users (id),
    requested_at     timestamptz   NOT NULL DEFAULT now(),
    decided_by       bigint        REFERENCES users (id),
    decided_at       timestamptz,
    decision_note    text,
    effective_date   date,         -- date the approved deduction is posted
    journal_entry_id bigint,
    cancelled_by     bigint        REFERENCES users (id),
    cancelled_at     timestamptz,
    cancel_reason    text,
    created_by       bigint        REFERENCES users (id),
    created_at       timestamptz   NOT NULL DEFAULT now(),
    updated_by       bigint        REFERENCES users (id),
    updated_at       timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT far_firm_id_uq  UNIQUE (firm_id, id),
    CONSTRAINT far_farmer_fk   FOREIGN KEY (firm_id, farmer_id)        REFERENCES parties (firm_id, id),
    CONSTRAINT far_purchase_fk FOREIGN KEY (firm_id, purchase_id)      REFERENCES purchases (firm_id, id),
    CONSTRAINT far_journal_fk  FOREIGN KEY (firm_id, journal_entry_id) REFERENCES journal_entries (firm_id, id),
    CONSTRAINT far_decided_ck  CHECK (status NOT IN ('approved', 'rejected') OR
        (decided_by IS NOT NULL AND decided_at IS NOT NULL)),
    CONSTRAINT far_approved_ck CHECK (status <> 'approved' OR
        (effective_date IS NOT NULL AND journal_entry_id IS NOT NULL)),
    CONSTRAINT far_cancel_ck   CHECK (status <> 'cancelled' OR
        (cancelled_by IS NOT NULL AND cancelled_at IS NOT NULL AND btrim(coalesce(cancel_reason, '')) <> ''))
);
CREATE INDEX far_pending_ix ON farmer_adjustment_requests (firm_id) WHERE status = 'pending';
CREATE INDEX far_farmer_ix  ON farmer_adjustment_requests (firm_id, farmer_id);
