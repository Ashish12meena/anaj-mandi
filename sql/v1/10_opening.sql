-- =====================================================================
-- Module: OPENING
-- Tables: opening_balance_entries
-- Data Model v2 §7.11  |  PRD v2 §16
-- (Runs before 11_money.sql because payment allocations can settle
--  opening farmer / client / unpaid-expense balances.)
--
-- Backend must enforce:
--   - Owner only. as_of_date = firms.go_live_date.
--   - Blocked when the go-live date is locked.
--   - Posting: Data Model §8.3 (opening rows). Stock entries also create an
--     'opening' stock movement and stock balance.
-- =====================================================================

CREATE TABLE opening_balance_entries (
    id                  bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id           uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,   -- the id used in URLs and the API
    firm_id             bigint        NOT NULL REFERENCES firms (id),
    as_of_date          date          NOT NULL,
    entry_type          text          NOT NULL
                        CHECK (entry_type IN ('money_account', 'farmer', 'client', 'stock', 'unpaid_expense')),
    money_account_id    bigint,
    party_id            bigint,
    godown_id           bigint,
    crop_id             bigint        REFERENCES crops (id),
    expense_category_id bigint,
    -- Signed. Farmer: + firm owes, - advance. Client: + client owes, - advance.
    -- Money: + balance. Stock: value. Unpaid expense: amount owed.
    amount              numeric(14,2) NOT NULL CHECK (amount <> 0),
    quantity_kg         numeric(14,3),   -- stock only
    bag_count           integer,
    cost_per_kg         numeric(18,6),   -- stock only
    payee_name          text,            -- unpaid expense only
    notes               text,
    status              text          NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'cancelled')),
    cancelled_by        bigint        REFERENCES users (id),
    cancelled_at        timestamptz,
    cancel_reason       text,
    created_by          bigint        REFERENCES users (id),
    created_at          timestamptz   NOT NULL DEFAULT now(),
    updated_by          bigint        REFERENCES users (id),
    updated_at          timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT obe_firm_id_uq  UNIQUE (firm_id, id),
    CONSTRAINT obe_account_fk  FOREIGN KEY (firm_id, money_account_id)    REFERENCES money_accounts (firm_id, id),
    CONSTRAINT obe_party_fk    FOREIGN KEY (firm_id, party_id)            REFERENCES parties (firm_id, id),
    CONSTRAINT obe_godown_fk   FOREIGN KEY (firm_id, godown_id)           REFERENCES godowns (firm_id, id),
    CONSTRAINT obe_category_fk FOREIGN KEY (firm_id, expense_category_id) REFERENCES expense_categories (firm_id, id),
    -- Exactly the right link columns for each type.
    CONSTRAINT obe_type_ck CHECK (
        (entry_type = 'money_account' AND money_account_id IS NOT NULL
            AND num_nonnulls(party_id, godown_id, crop_id, expense_category_id, quantity_kg, cost_per_kg) = 0) OR
        (entry_type IN ('farmer', 'client') AND party_id IS NOT NULL
            AND num_nonnulls(money_account_id, godown_id, crop_id, expense_category_id, quantity_kg, cost_per_kg) = 0) OR
        (entry_type = 'stock' AND godown_id IS NOT NULL AND crop_id IS NOT NULL
            AND quantity_kg > 0 AND cost_per_kg >= 0 AND amount > 0
            AND num_nonnulls(money_account_id, party_id, expense_category_id) = 0) OR
        (entry_type = 'unpaid_expense' AND expense_category_id IS NOT NULL AND amount > 0
            AND num_nonnulls(money_account_id, party_id, godown_id, crop_id, quantity_kg, cost_per_kg) = 0)),
    CONSTRAINT obe_cancel_ck CHECK (status <> 'cancelled' OR (cancelled_by IS NOT NULL AND cancelled_at IS NOT NULL))
);
CREATE INDEX obe_party_ix ON opening_balance_entries (firm_id, party_id) WHERE party_id IS NOT NULL;
