-- =====================================================================
-- One-off upgrade: correct the bag count (docs/bag-count-plan.md)
--
-- For a database created from sql/v1 BEFORE 25 Dec 2026. A new database
-- built from sql/v1 already has all of this: do not run it there.
--
--     psql -d <database> -v ON_ERROR_STOP=1 -f 2026-12-25_bag_corrections.sql
--
-- One transaction: either all of it is applied or none of it. No existing
-- row changes, and the backend from before this script keeps working.
-- =====================================================================

BEGIN;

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

-- A bag correction moves bags but no weight and no value; every other movement still moves weight.
ALTER TABLE stock_movements
    DROP CONSTRAINT stock_movements_movement_type_check,
    DROP CONSTRAINT stock_movements_source_type_check,
    DROP CONSTRAINT stock_movements_quantity_kg_check,
    DROP CONSTRAINT stock_movements_sign_ck;
ALTER TABLE stock_movements
    ADD CONSTRAINT stock_movements_movement_type_check
        CHECK (movement_type IN ('purchase_receipt', 'sale_dispatch', 'transfer_out', 'transfer_in',
                                 'adjustment', 'opening', 'reversal', 'bag_correction')),
    ADD CONSTRAINT stock_movements_source_type_check
        CHECK (source_type IN ('stock_receipt', 'sale', 'stock_transfer', 'stock_adjustment',
                               'opening_balance_entry', 'stock_bag_correction')),
    ADD CONSTRAINT stock_movements_quantity_ck CHECK (
        (source_type = 'stock_bag_correction' AND movement_type IN ('bag_correction', 'reversal') AND quantity_kg = 0
            AND cost_per_kg = 0 AND total_cost = 0 AND bag_count IS NOT NULL AND bag_count <> 0) OR
        (source_type <> 'stock_bag_correction' AND movement_type <> 'bag_correction' AND quantity_kg <> 0)),
    ADD CONSTRAINT stock_movements_sign_ck CHECK (
        (movement_type IN ('purchase_receipt', 'transfer_in', 'opening') AND quantity_kg > 0) OR
        (movement_type IN ('sale_dispatch', 'transfer_out')              AND quantity_kg < 0) OR
        (movement_type IN ('adjustment', 'reversal', 'bag_correction')));

COMMIT;
