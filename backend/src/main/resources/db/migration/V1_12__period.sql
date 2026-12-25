-- =====================================================================
-- Module: PERIOD
-- Tables: lock_events, financial_year_closures
-- Data Model v2 §9  |  PRD v2 §20.4
-- (The lock date itself is firms.lock_date.)
--
-- Backend must enforce (one central check used by every write):
--   - A record is locked when its business date <= firms.lock_date.
--     Locked records cannot be created, confirmed, cancelled or
--     re-allocated; drafts cannot be moved into a locked date.
--     Full table: Data Model §9.1.
--   - Allowed: an open-period payment allocated to a locked purchase/sale.
--   - Lock / unlock / year close: owner only; unlock needs a reason;
--     lock_date never later than today; write a lock_events row + audit.
--   - lock_events is append-only.
--   - Set changed_after_close when a record dated in a closed year is
--     created or cancelled after an unlock.
-- =====================================================================

CREATE TABLE lock_events (
    id             bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    firm_id        bigint      NOT NULL REFERENCES firms (id),
    event_type     text        NOT NULL CHECK (event_type IN ('lock', 'unlock', 'year_close')),
    old_lock_date  date,
    new_lock_date  date,
    financial_year text        CHECK (financial_year ~ '^[0-9]{4}-[0-9]{2}$'),   -- for year_close
    reason         text,
    user_id        bigint      NOT NULL REFERENCES users (id),
    at             timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT lock_events_unlock_ck CHECK (event_type <> 'unlock' OR
        (btrim(coalesce(reason, '')) <> '' AND (new_lock_date IS NULL OR new_lock_date < old_lock_date))),
    CONSTRAINT lock_events_lock_ck   CHECK (event_type <> 'lock' OR
        (new_lock_date IS NOT NULL AND (old_lock_date IS NULL OR new_lock_date > old_lock_date))),
    CONSTRAINT lock_events_close_ck  CHECK (event_type <> 'year_close' OR financial_year IS NOT NULL)
);
CREATE INDEX lock_events_firm_ix ON lock_events (firm_id, at);

CREATE TABLE financial_year_closures (
    id                  bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    firm_id             bigint      NOT NULL REFERENCES firms (id),
    financial_year      text        NOT NULL CHECK (financial_year ~ '^[0-9]{4}-[0-9]{2}$'),
    closed_by           bigint      NOT NULL REFERENCES users (id),
    closed_at           timestamptz NOT NULL DEFAULT now(),
    changed_after_close boolean     NOT NULL DEFAULT false,   -- reports for that year show a warning

    CONSTRAINT fy_closures_uq UNIQUE (firm_id, financial_year)
);
