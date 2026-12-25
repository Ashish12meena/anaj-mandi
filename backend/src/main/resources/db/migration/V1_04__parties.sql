-- =====================================================================
-- Module: PARTIES
-- Tables: parties (farmers and clients)
-- Data Model v2 §6  |  PRD v2 §7
-- Stored per firm: the same person dealing with two firms exists twice.
-- No vendor/transporter parties (payees are free text on expenses).
--
-- Backend must enforce:
--   - Duplicate mobile within a firm = warning only (no unique index).
--   - Parties with transactions are deactivated, never deleted.
--   - Wherever a farmer is expected (purchases, farmer payments, additional
--     deductions, Farmer payable journal lines) the party_type is 'farmer';
--     wherever a client is expected it is 'client'.
-- =====================================================================

CREATE TABLE parties (
    id           bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id    uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,   -- the id used in URLs and the API
    firm_id      bigint      NOT NULL REFERENCES firms (id),
    party_type   text        NOT NULL CHECK (party_type IN ('farmer', 'client')),
    name         text        NOT NULL CHECK (btrim(name) <> ''),
    mobile       text,       -- contact only, not verified
    email        text,       -- contact only, nothing is sent
    village_city text,
    address      text,
    district     text,
    state        text,
    notes        text,
    is_active    boolean     NOT NULL DEFAULT true,
    created_by   bigint      REFERENCES users (id),
    created_at   timestamptz NOT NULL DEFAULT now(),
    updated_by   bigint      REFERENCES users (id),
    updated_at   timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT parties_firm_id_uq UNIQUE (firm_id, id)
);
CREATE INDEX parties_name_ix   ON parties (firm_id, party_type, lower(name));
CREATE INDEX parties_mobile_ix ON parties (firm_id, mobile) WHERE mobile IS NOT NULL;
