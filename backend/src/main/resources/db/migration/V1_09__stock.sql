-- =====================================================================
-- Module: STOCK
-- Tables: stock_movements, stock_balances, stock_transfers, stock_adjustments,
--         stock_bag_corrections
-- Data Model v2 §7.6  |  PRD v2 §11
--
-- stock_movements is the source of truth for quantity; stock_balances
-- is a cache per godown + crop that can always be rebuilt from movements.
--
-- Backend must enforce:
--   - stock_movements are append-only: never UPDATE or DELETE. A cancel
--     inserts a 'reversal' movement (reverses_movement_id).
--   - Update stock_balances under a row lock (SELECT ... FOR UPDATE) in the
--     same transaction as each movement. Weighted average cost per godown + crop.
--   - Transfer: 'transfer_out' at source average cost + matching
--     'transfer_in' at the same cost per kg. No journal entry.
--   - Adjustment: valued at current average cost.
--   - Bag correction: changes only the bag count (0 kg, no value, no journal
--     entry); worked out from stock_balances.bag_count under its lock.
-- =====================================================================

CREATE TABLE stock_movements (
    id                   bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    firm_id              bigint        NOT NULL REFERENCES firms (id),
    godown_id            bigint        NOT NULL,
    crop_id              bigint        NOT NULL REFERENCES crops (id),
    movement_date        date          NOT NULL,
    movement_type        text          NOT NULL
                         CHECK (movement_type IN ('purchase_receipt', 'sale_dispatch', 'transfer_out', 'transfer_in',
                                                  'adjustment', 'opening', 'reversal', 'bag_correction')),
    quantity_kg          numeric(14,3) NOT NULL,                           -- signed: + in, - out; 0 only for a bag correction
    bag_count            integer,                                          -- signed
    cost_per_kg          numeric(18,6) NOT NULL CHECK (cost_per_kg >= 0),   -- in: source cost; out: current average
    total_cost           numeric(14,2) NOT NULL,                           -- signed, same sign as quantity
    source_type          text          NOT NULL
                         CHECK (source_type IN ('stock_receipt', 'sale', 'stock_transfer', 'stock_adjustment',
                                                'opening_balance_entry', 'stock_bag_correction')),
    source_id            bigint        NOT NULL,
    reverses_movement_id bigint,
    created_by           bigint        REFERENCES users (id),
    created_at           timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT stock_movements_firm_id_uq  UNIQUE (firm_id, id),
    CONSTRAINT stock_movements_reverses_uq UNIQUE (reverses_movement_id),
    CONSTRAINT stock_movements_godown_fk   FOREIGN KEY (firm_id, godown_id)            REFERENCES godowns (firm_id, id),
    CONSTRAINT stock_movements_reverses_fk FOREIGN KEY (firm_id, reverses_movement_id) REFERENCES stock_movements (firm_id, id),
    CONSTRAINT stock_movements_quantity_ck CHECK (
        (source_type = 'stock_bag_correction' AND movement_type IN ('bag_correction', 'reversal') AND quantity_kg = 0
            AND cost_per_kg = 0 AND total_cost = 0 AND bag_count IS NOT NULL AND bag_count <> 0) OR
        (source_type <> 'stock_bag_correction' AND movement_type <> 'bag_correction' AND quantity_kg <> 0)),
    CONSTRAINT stock_movements_sign_ck CHECK (
        (movement_type IN ('purchase_receipt', 'transfer_in', 'opening') AND quantity_kg > 0) OR
        (movement_type IN ('sale_dispatch', 'transfer_out')              AND quantity_kg < 0) OR
        (movement_type IN ('adjustment', 'reversal', 'bag_correction'))),
    CONSTRAINT stock_movements_reversal_ck  CHECK ((movement_type = 'reversal') = (reverses_movement_id IS NOT NULL)),
    CONSTRAINT stock_movements_cost_sign_ck CHECK (total_cost = 0 OR sign(total_cost) = sign(quantity_kg))
);
CREATE INDEX stock_movements_register_ix ON stock_movements (firm_id, godown_id, crop_id, movement_date);
CREATE INDEX stock_movements_source_ix   ON stock_movements (firm_id, source_type, source_id);

CREATE TABLE stock_balances (
    firm_id         bigint        NOT NULL REFERENCES firms (id),
    godown_id       bigint        NOT NULL,
    crop_id         bigint        NOT NULL REFERENCES crops (id),
    quantity_kg     numeric(14,3) NOT NULL DEFAULT 0 CHECK (quantity_kg >= 0),   -- never below zero
    bag_count       integer       NOT NULL DEFAULT 0,
    total_value     numeric(14,2) NOT NULL DEFAULT 0,
    avg_cost_per_kg numeric(18,6) NOT NULL DEFAULT 0 CHECK (avg_cost_per_kg >= 0),
    updated_at      timestamptz   NOT NULL DEFAULT now(),

    PRIMARY KEY (firm_id, godown_id, crop_id),
    CONSTRAINT stock_balances_godown_fk FOREIGN KEY (firm_id, godown_id) REFERENCES godowns (firm_id, id)
);

CREATE TABLE stock_transfers (
    id             bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id      uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,   -- the id used in URLs and the API
    firm_id        bigint        NOT NULL REFERENCES firms (id),
    transfer_date  date          NOT NULL,
    crop_id        bigint        NOT NULL REFERENCES crops (id),
    from_godown_id bigint        NOT NULL,
    to_godown_id   bigint        NOT NULL,
    quantity_kg    numeric(14,3) NOT NULL CHECK (quantity_kg > 0),
    bag_count      integer       CHECK (bag_count >= 0),
    cost_per_kg    numeric(18,6) NOT NULL CHECK (cost_per_kg >= 0),   -- source average at transfer time
    notes          text,
    status         text          NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'cancelled')),
    cancelled_by   bigint        REFERENCES users (id),
    cancelled_at   timestamptz,
    cancel_reason  text,
    created_by     bigint        REFERENCES users (id),
    created_at     timestamptz   NOT NULL DEFAULT now(),
    updated_by     bigint        REFERENCES users (id),
    updated_at     timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT stock_transfers_firm_id_uq UNIQUE (firm_id, id),
    CONSTRAINT stock_transfers_from_fk    FOREIGN KEY (firm_id, from_godown_id) REFERENCES godowns (firm_id, id),
    CONSTRAINT stock_transfers_to_fk      FOREIGN KEY (firm_id, to_godown_id)   REFERENCES godowns (firm_id, id),
    CONSTRAINT stock_transfers_godowns_ck CHECK (from_godown_id <> to_godown_id),
    CONSTRAINT stock_transfers_cancel_ck  CHECK (status <> 'cancelled' OR
        (cancelled_by IS NOT NULL AND cancelled_at IS NOT NULL AND btrim(coalesce(cancel_reason, '')) <> ''))
);
CREATE INDEX stock_transfers_date_ix ON stock_transfers (firm_id, transfer_date);

CREATE TABLE stock_adjustments (
    id              bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id       uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,   -- the id used in URLs and the API
    firm_id         bigint        NOT NULL REFERENCES firms (id),
    adjustment_date date          NOT NULL,
    godown_id       bigint        NOT NULL,
    crop_id         bigint        NOT NULL REFERENCES crops (id),
    quantity_kg     numeric(14,3) NOT NULL CHECK (quantity_kg <> 0),   -- signed
    cost_per_kg     numeric(18,6) NOT NULL CHECK (cost_per_kg >= 0),   -- current average
    value           numeric(14,2) NOT NULL,                           -- signed: quantity x cost
    reason          text          NOT NULL CHECK (reason IN ('moisture_loss', 'damage', 'count_correction', 'other')),
    notes           text,
    status          text          NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'cancelled')),
    cancelled_by    bigint        REFERENCES users (id),
    cancelled_at    timestamptz,
    cancel_reason   text,
    created_by      bigint        REFERENCES users (id),
    created_at      timestamptz   NOT NULL DEFAULT now(),
    updated_by      bigint        REFERENCES users (id),
    updated_at      timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT stock_adjustments_firm_id_uq UNIQUE (firm_id, id),
    CONSTRAINT stock_adjustments_godown_fk  FOREIGN KEY (firm_id, godown_id) REFERENCES godowns (firm_id, id),
    CONSTRAINT stock_adjustments_other_ck   CHECK (reason <> 'other' OR btrim(coalesce(notes, '')) <> ''),
    CONSTRAINT stock_adjustments_cancel_ck  CHECK (status <> 'cancelled' OR
        (cancelled_by IS NOT NULL AND cancelled_at IS NOT NULL AND btrim(coalesce(cancel_reason, '')) <> ''))
);
CREATE INDEX stock_adjustments_date_ix ON stock_adjustments (firm_id, adjustment_date);

CREATE TABLE stock_bag_corrections (
    id              bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id       uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,   -- the id used in URLs and the API
    firm_id         bigint        NOT NULL REFERENCES firms (id),
    correction_date date          NOT NULL,
    godown_id       bigint        NOT NULL,
    crop_id         bigint        NOT NULL REFERENCES crops (id),
    old_count       integer       NOT NULL CHECK (old_count >= 0),   -- what the balance held
    new_count       integer       NOT NULL CHECK (new_count >= 0),   -- full bags counted
    reason          text          NOT NULL CHECK (reason IN ('merged', 'split', 'torn', 'counting_mistake')),
    notes           text,
    status          text          NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'cancelled')),
    cancelled_by    bigint        REFERENCES users (id),
    cancelled_at    timestamptz,
    cancel_reason   text,
    created_by      bigint        REFERENCES users (id),
    created_at      timestamptz   NOT NULL DEFAULT now(),
    updated_by      bigint        REFERENCES users (id),
    updated_at      timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT stock_bag_corrections_firm_id_uq UNIQUE (firm_id, id),
    CONSTRAINT stock_bag_corrections_godown_fk  FOREIGN KEY (firm_id, godown_id) REFERENCES godowns (firm_id, id),
    CONSTRAINT stock_bag_corrections_count_ck   CHECK (new_count <> old_count),
    CONSTRAINT stock_bag_corrections_cancel_ck  CHECK (status <> 'cancelled' OR
        (cancelled_by IS NOT NULL AND cancelled_at IS NOT NULL AND btrim(coalesce(cancel_reason, '')) <> ''))
);
CREATE INDEX stock_bag_corrections_date_ix ON stock_bag_corrections (firm_id, correction_date);
